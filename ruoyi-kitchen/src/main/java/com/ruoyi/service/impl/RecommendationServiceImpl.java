package com.ruoyi.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.core.redis.RedisCache;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.config.RecommendationProperties;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.RecommendationBehaviorBatchRequest;
import com.ruoyi.domain.dto.RecommendationBehaviorRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.entity.ContentInteraction;
import com.ruoyi.domain.entity.RecommendationBehavior;
import com.ruoyi.domain.vo.FeedRecord;
import com.ruoyi.domain.vo.RecommendationCandidateRecord;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.enums.common.CodeValue;
import com.ruoyi.enums.community.ContentActionType;
import com.ruoyi.enums.recommendation.BehaviorSource;
import com.ruoyi.enums.recommendation.BehaviorTargetType;
import com.ruoyi.enums.recommendation.BehaviorType;
import com.ruoyi.enums.recommendation.RecommendationRecallChannel;
import com.ruoyi.mapper.BannerMapper;
import com.ruoyi.mapper.ContentInteractionMapper;
import com.ruoyi.mapper.FeedMapper;
import com.ruoyi.mapper.RecommendationBehaviorMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.service.IRecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** 基于近期行为、有限候选召回、内容热度与新鲜度的在线推荐实现。 */
@Slf4j
@Service
public class RecommendationServiceImpl implements IRecommendationService
{
    private static final String CATEGORY_PREFIX = "category:";
    private static final String TOPIC_PREFIX = "topic:";
    private static final String SESSION_CACHE_PREFIX = "recommendation:session:";
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final int MAX_PROFILE_CATEGORIES = 20;
    private static final int MAX_PROFILE_TOPICS = 30;

    private final RecommendationBehaviorMapper behaviorMapper;
    private final ContentInteractionMapper interactionMapper;
    private final RecipeMapper recipeMapper;
    private final FeedMapper feedMapper;
    private final ObjectMapper objectMapper;
    private final RecommendationProperties properties;
    private final RedisCache redisCache;
    private final BannerMapper bannerMapper;

    @Autowired
    public RecommendationServiceImpl(RecommendationBehaviorMapper behaviorMapper,
            ContentInteractionMapper interactionMapper, RecipeMapper recipeMapper, FeedMapper feedMapper,
            ObjectMapper objectMapper, RecommendationProperties properties, RedisCache redisCache,
            BannerMapper bannerMapper)
    {
        this.behaviorMapper = behaviorMapper;
        this.interactionMapper = interactionMapper;
        this.recipeMapper = recipeMapper;
        this.feedMapper = feedMapper;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.redisCache = redisCache;
        this.bannerMapper = bannerMapper;
    }

    /** 供不涉及轮播行为的纯推荐单元测试使用。 */
    RecommendationServiceImpl(RecommendationBehaviorMapper behaviorMapper,
            ContentInteractionMapper interactionMapper, RecipeMapper recipeMapper, FeedMapper feedMapper,
            ObjectMapper objectMapper, RecommendationProperties properties, RedisCache redisCache)
    {
        this(behaviorMapper, interactionMapper, recipeMapper, feedMapper, objectMapper, properties, redisCache, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordBehaviors(Long userId, RecommendationBehaviorBatchRequest request)
    {
        for (RecommendationBehaviorRequest item : request.getBehaviors())
        {
            validateRequest(item);
            validateBannerBehavior(item);
            RecommendationBehavior behavior = new RecommendationBehavior();
            behavior.setUserId(userId);
            behavior.setBehaviorType(item.getBehaviorType());
            behavior.setTargetType(item.getTargetType());
            behavior.setTargetId(item.getTargetId());
            behavior.setSource(item.getSource());
            behavior.setKeyword(normalizeKeyword(item.getKeyword()));
            behavior.setCreateTime(LocalDateTime.now());
            behaviorMapper.insert(behavior);
            increaseBannerCounter(item);
        }
    }

    @Override
    public void recordContentAction(Long userId, BehaviorTargetType targetType, Long targetId, BehaviorType behaviorType)
    {
        // 点赞和收藏以互动表的当前状态为唯一事实来源，避免同一动作在画像中重复计权。
        if (behaviorType == BehaviorType.LIKE || behaviorType == BehaviorType.FAVORITE)
        {
            return;
        }
        RecommendationBehavior behavior = new RecommendationBehavior();
        behavior.setUserId(userId);
        behavior.setBehaviorType(behaviorType.getValue());
        behavior.setTargetType(targetType.getValue());
        behavior.setTargetId(targetId);
        behavior.setSource(targetType == BehaviorTargetType.FEED
                ? BehaviorSource.COMMUNITY.getValue() : BehaviorSource.HOME.getValue());
        behavior.setCreateTime(LocalDateTime.now());
        behaviorMapper.insert(behavior);
    }

    @Override
    public RecommendationPage<Long> recommendRecipeIds(Long userId, RecipeQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor)
    {
        String requestId = resolveRequestId(recommendationRequestId);
        String signature = recipeQuerySignature(query);
        List<Long> cachedIds = loadSession(userId, BehaviorTargetType.RECIPE, requestId, signature);
        if (cachedIds != null)
        {
            return page(cachedIds, pageNum, pageSize, requestId, cursor);
        }

        UserSignals signals = loadSignals(userId);
        Map<String, CandidateProfile> profileByTarget = loadProfiles(userId, signals.profileBehaviors);
        Map<String, Double> preference = buildPreference(signals.profileBehaviors, profileByTarget);
        List<CandidateProfile> candidates = recallRecipeCandidates(userId, query, preference, requestSeed(requestId));
        List<Long> orderedIds = rank(userId, BehaviorTargetType.RECIPE, candidates, signals, preference);
        saveSession(userId, BehaviorTargetType.RECIPE, requestId, signature, orderedIds);
        return page(orderedIds, pageNum, pageSize, requestId, cursor);
    }

    @Override
    public RecommendationPage<Long> recommendFeedIds(Long userId, FeedQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor)
    {
        String requestId = resolveRequestId(recommendationRequestId);
        String signature = feedQuerySignature(query);
        List<Long> cachedIds = loadSession(userId, BehaviorTargetType.FEED, requestId, signature);
        if (cachedIds != null)
        {
            return page(cachedIds, pageNum, pageSize, requestId, cursor);
        }

        UserSignals signals = loadSignals(userId);
        Map<String, CandidateProfile> profileByTarget = loadProfiles(userId, signals.profileBehaviors);
        Map<String, Double> preference = buildPreference(signals.profileBehaviors, profileByTarget);
        List<CandidateProfile> candidates = recallFeedCandidates(userId, query, preference, requestSeed(requestId));
        List<Long> orderedIds = rank(userId, BehaviorTargetType.FEED, candidates, signals, preference);
        saveSession(userId, BehaviorTargetType.FEED, requestId, signature, orderedIds);
        return page(orderedIds, pageNum, pageSize, requestId, cursor);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int clearExpiredBehaviors()
    {
        return behaviorMapper.deleteBefore(LocalDateTime.now().minusDays(properties.getRetentionDays()));
    }

    private List<CandidateProfile> recallRecipeCandidates(Long userId, RecipeQuery query,
            Map<String, Double> preference, long seed)
    {
        List<Long> categoryIds = preferredCategoryIds(preference);
        List<String> topics = preferredTopics(preference);
        LinkedHashMap<Long, CandidateProfile> candidates = new LinkedHashMap<>();
        RecallLimits limits = recallLimits(!categoryIds.isEmpty() || !topics.isEmpty());
        if (limits.personalized > 0)
        {
            mergeCandidates(candidates, recipeMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                    RecommendationRecallChannel.PERSONALIZED.name(), limits.personalized, seed),
                    BehaviorTargetType.RECIPE);
        }
        mergeCandidates(candidates, recipeMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                RecommendationRecallChannel.POPULAR.name(), limits.popular, seed), BehaviorTargetType.RECIPE);
        mergeCandidates(candidates, recipeMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                RecommendationRecallChannel.FRESH.name(), limits.fresh, seed), BehaviorTargetType.RECIPE);
        mergeCandidates(candidates, recipeMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                RecommendationRecallChannel.EXPLORE.name(), limits.explore, seed), BehaviorTargetType.RECIPE);
        return new ArrayList<>(candidates.values());
    }

    private List<CandidateProfile> recallFeedCandidates(Long userId, FeedQuery query,
            Map<String, Double> preference, long seed)
    {
        List<Long> categoryIds = preferredCategoryIds(preference);
        List<String> topics = preferredTopics(preference);
        LinkedHashMap<Long, CandidateProfile> candidates = new LinkedHashMap<>();
        RecallLimits limits = recallLimits(!categoryIds.isEmpty() || !topics.isEmpty());
        if (limits.personalized > 0)
        {
            mergeCandidates(candidates, feedMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                    RecommendationRecallChannel.PERSONALIZED.name(), limits.personalized, seed),
                    BehaviorTargetType.FEED);
        }
        mergeCandidates(candidates, feedMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                RecommendationRecallChannel.POPULAR.name(), limits.popular, seed), BehaviorTargetType.FEED);
        mergeCandidates(candidates, feedMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                RecommendationRecallChannel.FRESH.name(), limits.fresh, seed), BehaviorTargetType.FEED);
        mergeCandidates(candidates, feedMapper.selectRecommendationCandidates(userId, query, categoryIds, topics,
                RecommendationRecallChannel.EXPLORE.name(), limits.explore, seed), BehaviorTargetType.FEED);
        return new ArrayList<>(candidates.values());
    }

    private RecallLimits recallLimits(boolean personalized)
    {
        int poolSize = properties.getCandidatePoolSize();
        if (!personalized)
        {
            int popular = poolSize / 2;
            int fresh = poolSize * 2 / 5;
            return new RecallLimits(0, popular, fresh, poolSize - popular - fresh);
        }
        int personalizedLimit = poolSize / 2;
        int popular = poolSize / 4;
        int fresh = poolSize / 5;
        return new RecallLimits(personalizedLimit, popular, fresh,
                poolSize - personalizedLimit - popular - fresh);
    }

    private void mergeCandidates(Map<Long, CandidateProfile> target,
            List<RecommendationCandidateRecord> records, BehaviorTargetType targetType)
    {
        for (RecommendationCandidateRecord record : records)
        {
            target.putIfAbsent(record.getTargetId(), toCandidate(targetType, record));
        }
    }

    private List<Long> rank(Long userId, BehaviorTargetType targetType, List<CandidateProfile> candidates,
            UserSignals signals, Map<String, Double> preference)
    {
        if (candidates.isEmpty())
        {
            return Collections.emptyList();
        }
        Set<String> excluded = excludedTargets(signals, targetType);
        List<CandidateProfile> available = new ArrayList<>();
        for (CandidateProfile candidate : candidates)
        {
            if (!userId.equals(candidate.authorId) && !excluded.contains(candidate.targetKey()))
            {
                available.add(candidate);
            }
        }
        score(available, preference);
        Comparator<CandidateProfile> comparator = candidateComparator();
        available.sort(comparator);
        List<CandidateProfile> diversified = diversify(available, comparator);
        List<Long> ids = new ArrayList<>(diversified.size());
        for (CandidateProfile candidate : diversified)
        {
            ids.add(candidate.id);
        }
        return ids;
    }

    private RecommendationPage<Long> page(List<Long> orderedIds, int pageNum, int pageSize, String requestId,
            Integer cursor)
    {
        int normalizedPageSize = Math.max(1, Math.min(pageSize, properties.getMaxPageSize()));
        int normalizedPageNum = Math.max(1, pageNum);
        long requestedStart = cursor == null
                ? (long) (normalizedPageNum - 1) * normalizedPageSize : Math.max(0, cursor);
        if (requestedStart >= orderedIds.size())
        {
            return new RecommendationPage<>(Collections.emptyList(), orderedIds.size(), requestId, null, false);
        }
        int start = (int) requestedStart;
        int end = Math.min(start + normalizedPageSize, orderedIds.size());
        boolean hasMore = end < orderedIds.size();
        Integer nextCursor = hasMore ? end : null;
        return new RecommendationPage<>(new ArrayList<>(orderedIds.subList(start, end)), orderedIds.size(), requestId,
                nextCursor, hasMore);
    }

    private UserSignals loadSignals(Long userId)
    {
        LocalDateTime beginTime = LocalDateTime.now().minusDays(properties.getRetentionDays());
        List<RecommendationBehavior> behaviorLogs = behaviorMapper.selectRecentByUser(userId, beginTime);
        List<ContentInteraction> interactions = interactionMapper.selectByUser(userId);
        List<RecommendationBehavior> profileBehaviors = new ArrayList<>();
        for (RecommendationBehavior behavior : behaviorLogs)
        {
            if (!BehaviorType.LIKE.getValue().equals(behavior.getBehaviorType())
                    && !BehaviorType.FAVORITE.getValue().equals(behavior.getBehaviorType()))
            {
                profileBehaviors.add(behavior);
            }
        }
        for (ContentInteraction interaction : interactions)
        {
            RecommendationBehavior behavior = new RecommendationBehavior();
            behavior.setTargetType(interaction.getTargetType());
            behavior.setTargetId(interaction.getTargetId());
            behavior.setCreateTime(interaction.getCreateTime());
            behavior.setBehaviorType(ContentActionType.LIKE.getValue().equals(interaction.getActionType())
                    ? BehaviorType.LIKE.getValue() : BehaviorType.FAVORITE.getValue());
            profileBehaviors.add(behavior);
        }
        return new UserSignals(behaviorLogs, interactions, profileBehaviors);
    }

    private Set<String> excludedTargets(UserSignals signals, BehaviorTargetType targetType)
    {
        Set<String> excluded = new HashSet<>();
        for (ContentInteraction interaction : signals.interactions)
        {
            if (targetType.getValue().equals(interaction.getTargetType())
                    && (ContentActionType.LIKE.getValue().equals(interaction.getActionType())
                    || ContentActionType.FAVORITE.getValue().equals(interaction.getActionType())))
            {
                excluded.add(targetKey(interaction.getTargetType(), interaction.getTargetId()));
            }
        }
        LocalDateTime exposureBeginTime = LocalDateTime.now().minusDays(properties.getExposureExclusionDays());
        for (RecommendationBehavior behavior : signals.behaviorLogs)
        {
            if (targetType.getValue().equals(behavior.getTargetType())
                    && BehaviorType.EXPOSURE.getValue().equals(behavior.getBehaviorType())
                    && behavior.getTargetId() != null && behavior.getCreateTime() != null
                    && !behavior.getCreateTime().isBefore(exposureBeginTime))
            {
                excluded.add(targetKey(behavior.getTargetType(), behavior.getTargetId()));
            }
        }
        return excluded;
    }

    private Map<String, CandidateProfile> loadProfiles(Long userId, List<RecommendationBehavior> behaviors)
    {
        Set<Long> recipeIds = new HashSet<>();
        Set<Long> feedIds = new HashSet<>();
        for (RecommendationBehavior behavior : behaviors)
        {
            if (behavior.getTargetId() == null)
            {
                continue;
            }
            if (BehaviorTargetType.RECIPE.getValue().equals(behavior.getTargetType()))
            {
                recipeIds.add(behavior.getTargetId());
            }
            if (BehaviorTargetType.FEED.getValue().equals(behavior.getTargetType()))
            {
                feedIds.add(behavior.getTargetId());
            }
        }
        Map<String, CandidateProfile> profiles = new HashMap<>();
        if (!recipeIds.isEmpty())
        {
            for (RecipeRecord record : recipeMapper.selectPublicByIds(userId, recipeIds))
            {
                CandidateProfile candidate = toRecipeCandidate(record);
                profiles.put(candidate.targetKey(), candidate);
            }
        }
        if (!feedIds.isEmpty())
        {
            for (FeedRecord record : feedMapper.selectPublicByIds(userId, feedIds))
            {
                CandidateProfile candidate = toFeedCandidate(record);
                profiles.put(candidate.targetKey(), candidate);
            }
        }
        return profiles;
    }

    private Map<String, Double> buildPreference(List<RecommendationBehavior> behaviors,
            Map<String, CandidateProfile> profiles)
    {
        Map<String, Double> preference = new HashMap<>();
        for (RecommendationBehavior behavior : behaviors)
        {
            double weight = behaviorWeight(behavior.getBehaviorType()) * timeDecay(behavior.getCreateTime());
            if (weight <= 0)
            {
                continue;
            }
            CandidateProfile profile = profiles.get(targetKey(behavior.getTargetType(), behavior.getTargetId()));
            if (profile != null)
            {
                addFeatures(preference, profile.features, weight);
            }
            if (BehaviorType.SEARCH.getValue().equals(behavior.getBehaviorType()) && behavior.getKeyword() != null)
            {
                preference.merge(behavior.getKeyword(), weight, Double::sum);
            }
        }
        return preference;
    }

    private void score(List<CandidateProfile> candidates, Map<String, Double> preference)
    {
        double maxPersonalization = 0;
        double maxPopularity = 0;
        for (CandidateProfile candidate : candidates)
        {
            double personalization = 0;
            for (String feature : candidate.features)
            {
                personalization += preference.getOrDefault(feature, 0D);
            }
            for (Map.Entry<String, Double> entry : preference.entrySet())
            {
                if (!entry.getKey().startsWith(CATEGORY_PREFIX) && !entry.getKey().startsWith(TOPIC_PREFIX)
                        && candidate.searchText.contains(entry.getKey()))
                {
                    personalization += entry.getValue();
                }
            }
            candidate.personalization = personalization;
            candidate.popularity = Math.log1p(candidate.likeCount * 2D + candidate.favoriteCount * 3D
                    + candidate.commentCount + candidate.viewCount * 0.2D);
            candidate.freshness = freshness(candidate.publishedTime);
            maxPersonalization = Math.max(maxPersonalization, candidate.personalization);
            maxPopularity = Math.max(maxPopularity, candidate.popularity);
        }
        for (CandidateProfile candidate : candidates)
        {
            double personalization = maxPersonalization == 0 ? 0 : candidate.personalization / maxPersonalization;
            double popularity = maxPopularity == 0 ? 0 : candidate.popularity / maxPopularity;
            candidate.score = personalization * properties.getPersonalizationRatio()
                    + popularity * properties.getPopularityRatio()
                    + candidate.freshness * properties.getFreshnessRatio();
        }
    }

    private Comparator<CandidateProfile> candidateComparator()
    {
        return Comparator.comparingDouble(CandidateProfile::getScore).reversed()
                .thenComparing(CandidateProfile::getPublishedTime, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CandidateProfile::getId, Comparator.reverseOrder());
    }

    /** 通过特征分桶和堆合并避免 ArrayList 中间删除造成的平方复杂度。 */
    private List<CandidateProfile> diversify(List<CandidateProfile> sorted,
            Comparator<CandidateProfile> comparator)
    {
        if (sorted.isEmpty())
        {
            return Collections.emptyList();
        }
        Map<String, ArrayDeque<CandidateProfile>> buckets = new LinkedHashMap<>();
        for (CandidateProfile candidate : sorted)
        {
            buckets.computeIfAbsent(candidate.diversityFeature, key -> new ArrayDeque<>()).addLast(candidate);
        }
        PriorityQueue<CandidateProfile> heads = new PriorityQueue<>(comparator);
        for (ArrayDeque<CandidateProfile> bucket : buckets.values())
        {
            heads.add(bucket.peekFirst());
        }

        List<CandidateProfile> result = new ArrayList<>(sorted.size());
        String lastFeature = null;
        int consecutive = 0;
        while (!heads.isEmpty())
        {
            CandidateProfile selected = heads.poll();
            if (selected.diversityFeature.equals(lastFeature)
                    && consecutive >= properties.getMaxConsecutiveSameFeature() && !heads.isEmpty())
            {
                CandidateProfile alternative = heads.poll();
                heads.add(selected);
                selected = alternative;
            }
            ArrayDeque<CandidateProfile> selectedBucket = buckets.get(selected.diversityFeature);
            selectedBucket.removeFirst();
            if (!selectedBucket.isEmpty())
            {
                heads.add(selectedBucket.peekFirst());
            }
            if (selected.diversityFeature.equals(lastFeature))
            {
                consecutive++;
            }
            else
            {
                lastFeature = selected.diversityFeature;
                consecutive = 1;
            }
            result.add(selected);
        }
        return result;
    }

    private List<Long> preferredCategoryIds(Map<String, Double> preference)
    {
        List<Long> categoryIds = new ArrayList<>();
        for (String value : topPreferenceValues(preference, CATEGORY_PREFIX, MAX_PROFILE_CATEGORIES))
        {
            try
            {
                categoryIds.add(Long.valueOf(value));
            }
            catch (NumberFormatException ignored)
            {
                log.debug("忽略无法解析的推荐分类特征: {}", value);
            }
        }
        return categoryIds;
    }

    private List<String> preferredTopics(Map<String, Double> preference)
    {
        return topPreferenceValues(preference, TOPIC_PREFIX, MAX_PROFILE_TOPICS);
    }

    private List<String> topPreferenceValues(Map<String, Double> preference, String prefix, int limit)
    {
        return preference.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(entry -> entry.getKey().substring(prefix.length()))
                .toList();
    }

    private CandidateProfile toCandidate(BehaviorTargetType targetType, RecommendationCandidateRecord record)
    {
        List<String> features = new ArrayList<>();
        if (record.getCategoryId() != null)
        {
            features.add(CATEGORY_PREFIX + record.getCategoryId());
        }
        for (String label : readStrings(record.getLabelsJson()))
        {
            features.add(TOPIC_PREFIX + normalizeText(label));
        }
        return new CandidateProfile(targetType.getValue(), record.getTargetId(), record.getAuthorId(), features,
                normalizeText(record.getSearchText()), record.getPublishedTime(), record.getLikeCount(),
                record.getFavoriteCount(), record.getCommentCount(), record.getViewCount());
    }

    private CandidateProfile toRecipeCandidate(RecipeRecord record)
    {
        List<String> features = new ArrayList<>();
        if (record.getCategoryId() != null)
        {
            features.add(CATEGORY_PREFIX + record.getCategoryId());
        }
        for (String tag : readStrings(record.getTagsJson()))
        {
            features.add(TOPIC_PREFIX + normalizeText(tag));
        }
        return new CandidateProfile(BehaviorTargetType.RECIPE.getValue(), record.getRecipeId(), record.getAuthorId(),
                features, searchable(record.getTitle(), record.getSummary(), record.getTagsJson()),
                record.getPublishedTime(), record.getLikeCount(), record.getFavoriteCount(), record.getCommentCount(),
                record.getViewCount());
    }

    private CandidateProfile toFeedCandidate(FeedRecord record)
    {
        List<String> features = new ArrayList<>();
        if (record.getRecipeCategoryId() != null)
        {
            features.add(CATEGORY_PREFIX + record.getRecipeCategoryId());
        }
        for (String topic : readStrings(record.getTopicsJson()))
        {
            features.add(TOPIC_PREFIX + normalizeText(topic));
        }
        return new CandidateProfile(BehaviorTargetType.FEED.getValue(), record.getFeedId(), record.getAuthorId(),
                features, searchable(record.getContent(), record.getTopicsJson(), record.getRecipeTitle()),
                record.getPublishedTime(), record.getLikeCount(), 0, record.getCommentCount(), 0);
    }

    private String resolveRequestId(String requestId)
    {
        if (requestId == null || requestId.isBlank())
        {
            return UUID.randomUUID().toString().replace("-", "");
        }
        if (!REQUEST_ID_PATTERN.matcher(requestId).matches())
        {
            throw new ServiceException("推荐请求ID格式不合法");
        }
        return requestId;
    }

    private List<Long> loadSession(Long userId, BehaviorTargetType targetType, String requestId, String signature)
    {
        try
        {
            Object cached = redisCache.getCacheObject(sessionCacheKey(userId, targetType, requestId, signature));
            if (!(cached instanceof List<?> cachedList))
            {
                return null;
            }
            List<Long> ids = new ArrayList<>(cachedList.size());
            for (Object value : cachedList)
            {
                if (value instanceof Number number)
                {
                    ids.add(number.longValue());
                }
            }
            return ids;
        }
        catch (RuntimeException exception)
        {
            log.warn("读取推荐批次缓存失败，降级为重新计算，userId={}, requestId={}", userId, requestId, exception);
            return null;
        }
    }

    private void saveSession(Long userId, BehaviorTargetType targetType, String requestId, String signature,
            List<Long> orderedIds)
    {
        try
        {
            redisCache.setCacheObject(sessionCacheKey(userId, targetType, requestId, signature),
                    new ArrayList<>(orderedIds), properties.getSessionTtlMinutes(), TimeUnit.MINUTES);
        }
        catch (RuntimeException exception)
        {
            log.warn("保存推荐批次缓存失败，本次结果仍正常返回，userId={}, requestId={}", userId, requestId, exception);
        }
    }

    private String sessionCacheKey(Long userId, BehaviorTargetType targetType, String requestId, String signature)
    {
        return SESSION_CACHE_PREFIX + targetType.getValue() + ':' + userId + ':' + requestId + ':'
                + signatureDigest(signature);
    }

    private String signatureDigest(String signature)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(signature.getBytes(StandardCharsets.UTF_8)));
        }
        catch (Exception exception)
        {
            return Integer.toUnsignedString(signature.hashCode(), 36);
        }
    }

    private String recipeQuerySignature(RecipeQuery query)
    {
        return String.join("|", normalizeText(query.getKeyword()), String.valueOf(query.getCategoryId()),
                normalizeText(query.getDifficulty()), normalizeText(query.getAuditStatus()),
                normalizeText(query.getPublishStatus()));
    }

    private String feedQuerySignature(FeedQuery query)
    {
        return String.join("|", normalizeText(query.getKeyword()), normalizeText(query.getTopic()),
                normalizeText(query.getAuditStatus()), normalizeText(query.getVisibility()));
    }

    private long requestSeed(String requestId)
    {
        return Integer.toUnsignedLong(requestId.hashCode());
    }

    private void validateRequest(RecommendationBehaviorRequest request)
    {
        if (!CodeValue.contains(BehaviorType.class, request.getBehaviorType())
                || !CodeValue.contains(BehaviorTargetType.class, request.getTargetType())
                || !CodeValue.contains(BehaviorSource.class, request.getSource()))
        {
            throw new ServiceException("推荐行为参数不合法");
        }
        boolean search = BehaviorType.SEARCH.getValue().equals(request.getBehaviorType());
        if (request.getTargetId() != null && request.getTargetId() <= 0)
        {
            throw new ServiceException("目标ID必须大于0");
        }
        if (!search && (request.getTargetId() == null || request.getTargetId() <= 0))
        {
            throw new ServiceException("非搜索行为必须提供有效的目标ID");
        }
        if (search && normalizeKeyword(request.getKeyword()) == null)
        {
            throw new ServiceException("搜索行为必须提供搜索词");
        }
        if (!search && normalizeKeyword(request.getKeyword()) != null)
        {
            throw new ServiceException("非搜索行为不能携带搜索词");
        }
    }

    private void validateBannerBehavior(RecommendationBehaviorRequest request)
    {
        if (!BehaviorTargetType.BANNER.getValue().equals(request.getTargetType()))
        {
            return;
        }
        boolean exposure = BehaviorType.EXPOSURE.getValue().equals(request.getBehaviorType());
        boolean click = BehaviorType.CLICK.getValue().equals(request.getBehaviorType());
        if ((!exposure && !click) || !BehaviorSource.BANNER.getValue().equals(request.getSource()))
        {
            throw new ServiceException("轮播图只允许上报来源为轮播的曝光或点击行为");
        }
        if (bannerMapper == null || bannerMapper.selectById(request.getTargetId()) == null)
        {
            throw new ServiceException("轮播图不存在");
        }
    }

    private void increaseBannerCounter(RecommendationBehaviorRequest request)
    {
        if (!BehaviorTargetType.BANNER.getValue().equals(request.getTargetType()))
        {
            return;
        }
        int updated = BehaviorType.EXPOSURE.getValue().equals(request.getBehaviorType())
                ? bannerMapper.increaseShowCount(request.getTargetId(), 1)
                : bannerMapper.increaseClickCount(request.getTargetId(), 1);
        if (updated == 0)
        {
            throw new ServiceException("轮播图不存在");
        }
    }

    private double behaviorWeight(String behaviorType)
    {
        if (BehaviorType.EXPOSURE.getValue().equals(behaviorType)) return properties.getExposureWeight();
        if (BehaviorType.CLICK.getValue().equals(behaviorType)) return properties.getClickWeight();
        if (BehaviorType.VIEW.getValue().equals(behaviorType)) return properties.getViewWeight();
        if (BehaviorType.SEARCH.getValue().equals(behaviorType)) return properties.getSearchWeight();
        if (BehaviorType.LIKE.getValue().equals(behaviorType)) return properties.getLikeWeight();
        if (BehaviorType.FAVORITE.getValue().equals(behaviorType)) return properties.getFavoriteWeight();
        return 0;
    }

    private double timeDecay(LocalDateTime createTime)
    {
        if (createTime == null) return 0;
        long days = Math.max(0, Duration.between(createTime, LocalDateTime.now()).toDays());
        return Math.exp(-(double) days / properties.getBehaviorDecayDays());
    }

    private double freshness(LocalDateTime publishedTime)
    {
        if (publishedTime == null) return 0;
        long days = Math.max(0, Duration.between(publishedTime, LocalDateTime.now()).toDays());
        return Math.exp(-(double) days / properties.getFreshnessDecayDays());
    }

    private void addFeatures(Map<String, Double> preference, Collection<String> features, double weight)
    {
        for (String feature : features)
        {
            preference.merge(feature, weight, Double::sum);
        }
    }

    private List<String> readStrings(String json)
    {
        if (json == null || json.trim().isEmpty()) return Collections.emptyList();
        try
        {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        }
        catch (Exception ignored)
        {
            return Collections.emptyList();
        }
    }

    private String searchable(String... values)
    {
        StringBuilder builder = new StringBuilder();
        for (String value : values)
        {
            if (value != null)
            {
                builder.append(value).append(' ');
            }
        }
        return normalizeText(builder.toString());
    }

    private String normalizeKeyword(String keyword)
    {
        if (keyword == null || keyword.trim().isEmpty()) return null;
        return normalizeText(keyword.trim());
    }

    private String normalizeText(String value)
    {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).trim();
    }

    private String targetKey(String targetType, Long targetId)
    {
        return targetType + ":" + (targetId == null ? "" : targetId);
    }

    @RequiredArgsConstructor
    private static class UserSignals
    {
        private final List<RecommendationBehavior> behaviorLogs;
        private final List<ContentInteraction> interactions;
        private final List<RecommendationBehavior> profileBehaviors;
    }

    @RequiredArgsConstructor
    private static class RecallLimits
    {
        private final int personalized;
        private final int popular;
        private final int fresh;
        private final int explore;
    }

    private static class CandidateProfile
    {
        private final String targetType;
        private final Long id;
        private final Long authorId;
        private final List<String> features;
        private final String searchText;
        private final LocalDateTime publishedTime;
        private final int likeCount;
        private final int favoriteCount;
        private final int commentCount;
        private final int viewCount;
        private final String diversityFeature;
        private double personalization;
        private double popularity;
        private double freshness;
        private double score;

        private CandidateProfile(String targetType, Long id, Long authorId, List<String> features, String searchText,
                LocalDateTime publishedTime, Integer likeCount, Integer favoriteCount, Integer commentCount,
                Integer viewCount)
        {
            this.targetType = targetType;
            this.id = id;
            this.authorId = authorId;
            this.features = features;
            this.searchText = searchText;
            this.publishedTime = publishedTime;
            this.likeCount = likeCount == null ? 0 : likeCount;
            this.favoriteCount = favoriteCount == null ? 0 : favoriteCount;
            this.commentCount = commentCount == null ? 0 : commentCount;
            this.viewCount = viewCount == null ? 0 : viewCount;
            this.diversityFeature = features.isEmpty() ? "none:" + id : features.get(0);
        }

        private String targetKey()
        {
            return targetType + ":" + id;
        }

        private Long getId()
        {
            return id;
        }

        private LocalDateTime getPublishedTime()
        {
            return publishedTime;
        }

        private double getScore()
        {
            return score;
        }
    }
}
