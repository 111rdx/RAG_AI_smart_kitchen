package com.ruoyi.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.config.RecommendationProperties;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.RecommendationBehaviorBatchRequest;
import com.ruoyi.domain.dto.RecommendationBehaviorRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.entity.ContentInteraction;
import com.ruoyi.domain.entity.RecommendationBehavior;
import com.ruoyi.domain.vo.FeedRecord;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.enums.common.CodeValue;
import com.ruoyi.enums.community.ContentActionType;
import com.ruoyi.enums.recommendation.BehaviorSource;
import com.ruoyi.enums.recommendation.BehaviorTargetType;
import com.ruoyi.enums.recommendation.BehaviorType;
import com.ruoyi.mapper.ContentInteractionMapper;
import com.ruoyi.mapper.FeedMapper;
import com.ruoyi.mapper.RecommendationBehaviorMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.service.IRecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 基于最近行为、内容热度与新鲜度的在线推荐实现。 */
@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements IRecommendationService
{
    private static final String CATEGORY_PREFIX = "category:";
    private static final String TOPIC_PREFIX = "topic:";

    private final RecommendationBehaviorMapper behaviorMapper;
    private final ContentInteractionMapper interactionMapper;
    private final RecipeMapper recipeMapper;
    private final FeedMapper feedMapper;
    private final ObjectMapper objectMapper;
    private final RecommendationProperties properties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordBehaviors(Long userId, RecommendationBehaviorBatchRequest request)
    {
        for (RecommendationBehaviorRequest item : request.getBehaviors())
        {
            validateRequest(item);
            RecommendationBehavior behavior = new RecommendationBehavior();
            behavior.setUserId(userId);
            behavior.setBehaviorType(item.getBehaviorType());
            behavior.setTargetType(item.getTargetType());
            behavior.setTargetId(item.getTargetId());
            behavior.setSource(item.getSource());
            behavior.setKeyword(normalizeKeyword(item.getKeyword()));
            behavior.setCreateTime(LocalDateTime.now());
            behaviorMapper.insert(behavior);
        }
    }

    @Override
    public void recordContentAction(Long userId, BehaviorTargetType targetType, Long targetId, BehaviorType behaviorType)
    {
        RecommendationBehavior behavior = new RecommendationBehavior();
        behavior.setUserId(userId);
        behavior.setBehaviorType(behaviorType.getValue());
        behavior.setTargetType(targetType.getValue());
        behavior.setTargetId(targetId);
        behavior.setSource(targetType == BehaviorTargetType.FEED ? BehaviorSource.COMMUNITY.getValue() : BehaviorSource.HOME.getValue());
        behavior.setCreateTime(LocalDateTime.now());
        behaviorMapper.insert(behavior);
    }

    @Override
    public RecommendationPage<Long> recommendRecipeIds(Long userId, RecipeQuery query, int pageNum, int pageSize)
    {
        List<RecipeRecord> records = recipeMapper.selectPublicList(query);
        List<CandidateProfile> candidates = new ArrayList<>();
        for (RecipeRecord record : records)
        {
            candidates.add(toRecipeCandidate(record));
        }
        return rank(userId, candidates, pageNum, pageSize);
    }

    @Override
    public RecommendationPage<Long> recommendFeedIds(Long userId, FeedQuery query, int pageNum, int pageSize)
    {
        List<FeedRecord> records = feedMapper.selectPublicList(query);
        List<CandidateProfile> candidates = new ArrayList<>();
        for (FeedRecord record : records)
        {
            candidates.add(toFeedCandidate(record));
        }
        return rank(userId, candidates, pageNum, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int clearExpiredBehaviors()
    {
        return behaviorMapper.deleteBefore(LocalDateTime.now().minusDays(properties.getRetentionDays()));
    }

    private RecommendationPage<Long> rank(Long userId, List<CandidateProfile> candidates, int pageNum, int pageSize)
    {
        if (candidates.isEmpty())
        {
            return new RecommendationPage<>(Collections.emptyList(), 0);
        }
        List<RecommendationBehavior> behaviors = loadBehaviors(userId);
        Set<String> excluded = excludedTargets(userId);
        Map<String, CandidateProfile> profileByTarget = loadProfiles(behaviors);
        Map<String, Double> preference = buildPreference(behaviors, profileByTarget);
        List<CandidateProfile> available = new ArrayList<>();
        for (CandidateProfile candidate : candidates)
        {
            if (!candidate.authorId.equals(userId) && !excluded.contains(candidate.targetKey()))
            {
                available.add(candidate);
            }
        }
        score(available, preference);
        available.sort(Comparator.comparingDouble(CandidateProfile::getScore).reversed()
                .thenComparing(CandidateProfile::getPublishedTime, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CandidateProfile::getId, Comparator.reverseOrder()));
        List<CandidateProfile> diversified = diversify(available);
        int normalizedPageSize = Math.max(1, Math.min(pageSize, properties.getMaxPageSize()));
        int normalizedPageNum = Math.max(1, pageNum);
        long start = (long) (normalizedPageNum - 1) * normalizedPageSize;
        if (start >= diversified.size())
        {
            return new RecommendationPage<>(Collections.emptyList(), diversified.size());
        }
        int end = (int) Math.min(start + normalizedPageSize, diversified.size());
        List<Long> ids = new ArrayList<>();
        for (CandidateProfile candidate : diversified.subList((int) start, end))
        {
            ids.add(candidate.id);
        }
        return new RecommendationPage<>(ids, diversified.size());
    }

    private List<RecommendationBehavior> loadBehaviors(Long userId)
    {
        List<RecommendationBehavior> behaviors = new ArrayList<>(behaviorMapper.selectRecentByUser(userId,
                LocalDateTime.now().minusDays(properties.getRetentionDays())));
        for (ContentInteraction interaction : interactionMapper.selectByUser(userId))
        {
            RecommendationBehavior behavior = new RecommendationBehavior();
            behavior.setTargetType(interaction.getTargetType());
            behavior.setTargetId(interaction.getTargetId());
            behavior.setCreateTime(interaction.getCreateTime());
            behavior.setBehaviorType(ContentActionType.LIKE.getValue().equals(interaction.getActionType())
                    ? BehaviorType.LIKE.getValue() : BehaviorType.FAVORITE.getValue());
            behaviors.add(behavior);
        }
        return behaviors;
    }

    private Set<String> excludedTargets(Long userId)
    {
        Set<String> excluded = new HashSet<>();
        for (ContentInteraction interaction : interactionMapper.selectByUser(userId))
        {
            if (ContentActionType.LIKE.getValue().equals(interaction.getActionType())
                    || ContentActionType.FAVORITE.getValue().equals(interaction.getActionType()))
            {
                excluded.add(targetKey(interaction.getTargetType(), interaction.getTargetId()));
            }
        }
        return excluded;
    }

    private Map<String, CandidateProfile> loadProfiles(List<RecommendationBehavior> behaviors)
    {
        Set<Long> recipeIds = new HashSet<>();
        Set<Long> feedIds = new HashSet<>();
        for (RecommendationBehavior behavior : behaviors)
        {
            if (behavior.getTargetId() == null) continue;
            if (BehaviorTargetType.RECIPE.getValue().equals(behavior.getTargetType())) recipeIds.add(behavior.getTargetId());
            if (BehaviorTargetType.FEED.getValue().equals(behavior.getTargetType())) feedIds.add(behavior.getTargetId());
        }
        Map<String, CandidateProfile> profiles = new HashMap<>();
        if (!recipeIds.isEmpty())
        {
            for (RecipeRecord record : recipeMapper.selectPublicByIds(recipeIds))
            {
                CandidateProfile candidate = toRecipeCandidate(record);
                profiles.put(candidate.targetKey(), candidate);
            }
        }
        if (!feedIds.isEmpty())
        {
            for (FeedRecord record : feedMapper.selectPublicByIds(feedIds))
            {
                CandidateProfile candidate = toFeedCandidate(record);
                profiles.put(candidate.targetKey(), candidate);
            }
        }
        return profiles;
    }

    private Map<String, Double> buildPreference(List<RecommendationBehavior> behaviors, Map<String, CandidateProfile> profiles)
    {
        Map<String, Double> preference = new HashMap<>();
        for (RecommendationBehavior behavior : behaviors)
        {
            double weight = behaviorWeight(behavior.getBehaviorType()) * timeDecay(behavior.getCreateTime());
            if (weight <= 0) continue;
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
                    + popularity * properties.getPopularityRatio() + candidate.freshness * properties.getFreshnessRatio();
        }
    }

    private List<CandidateProfile> diversify(List<CandidateProfile> sorted)
    {
        List<CandidateProfile> remaining = new ArrayList<>(sorted);
        List<CandidateProfile> result = new ArrayList<>(sorted.size());
        String lastFeature = null;
        int consecutive = 0;
        while (!remaining.isEmpty())
        {
            int index = 0;
            if (lastFeature != null && consecutive >= properties.getMaxConsecutiveSameFeature())
            {
                for (int i = 0; i < remaining.size(); i++)
                {
                    if (!lastFeature.equals(remaining.get(i).diversityFeature))
                    {
                        index = i;
                        break;
                    }
                }
            }
            CandidateProfile selected = remaining.remove(index);
            if (selected.diversityFeature.equals(lastFeature)) consecutive++;
            else
            {
                lastFeature = selected.diversityFeature;
                consecutive = 1;
            }
            result.add(selected);
        }
        return result;
    }

    private CandidateProfile toRecipeCandidate(RecipeRecord record)
    {
        List<String> features = new ArrayList<>();
        if (record.getCategoryId() != null) features.add(CATEGORY_PREFIX + record.getCategoryId());
        for (String tag : readStrings(record.getTagsJson())) features.add(TOPIC_PREFIX + normalizeText(tag));
        return new CandidateProfile(BehaviorTargetType.RECIPE.getValue(), record.getRecipeId(), record.getAuthorId(), features,
                searchable(record.getTitle(), record.getSummary(), record.getTagsJson()), record.getPublishedTime(), record.getLikeCount(),
                record.getFavoriteCount(), record.getCommentCount(), record.getViewCount());
    }

    private CandidateProfile toFeedCandidate(FeedRecord record)
    {
        List<String> features = new ArrayList<>();
        if (record.getRecipeCategoryId() != null) features.add(CATEGORY_PREFIX + record.getRecipeCategoryId());
        for (String topic : readStrings(record.getTopicsJson())) features.add(TOPIC_PREFIX + normalizeText(topic));
        return new CandidateProfile(BehaviorTargetType.FEED.getValue(), record.getFeedId(), record.getAuthorId(), features,
                searchable(record.getContent(), record.getTopicsJson(), record.getRecipeTitle()), record.getPublishedTime(), record.getLikeCount(),
                0, record.getCommentCount(), 0);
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
        for (String feature : features) preference.merge(feature, weight, Double::sum);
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
            if (value != null) builder.append(value).append(' ');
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
                LocalDateTime publishedTime, Integer likeCount, Integer favoriteCount, Integer commentCount, Integer viewCount)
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
