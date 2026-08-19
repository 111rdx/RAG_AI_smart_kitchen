package com.ruoyi.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.FeedSaveRequest;
import com.ruoyi.domain.entity.Feed;
import com.ruoyi.domain.vo.FeedRecord;
import com.ruoyi.domain.vo.FeedResponse;
import com.ruoyi.domain.vo.FeedTopicResponse;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.enums.common.CodeValue;
import com.ruoyi.enums.community.*;
import com.ruoyi.enums.recommendation.BehaviorTargetType;
import com.ruoyi.enums.recommendation.BehaviorType;
import com.ruoyi.mapper.ContentInteractionMapper;
import com.ruoyi.mapper.FeedMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.mapper.UserFollowMapper;
import com.ruoyi.mapping.FeedMapping;
import com.ruoyi.service.IFeedService;
import com.ruoyi.service.INotificationService;
import com.ruoyi.service.IRecommendationService;
import com.ruoyi.service.IUserPrivacyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class FeedServiceImpl implements IFeedService
{
    private final FeedMapper feedMapper;
    private final RecipeMapper recipeMapper;
    private final ContentInteractionMapper interactionMapper;
    private final UserFollowMapper userFollowMapper;
    private final ObjectMapper objectMapper;
    private final FeedMapping feedMapping;
    private final INotificationService notificationService;
    private final IUserPrivacyService privacyService;
    private final IRecommendationService recommendationService;

    @Autowired
    public FeedServiceImpl(FeedMapper feedMapper, RecipeMapper recipeMapper, ContentInteractionMapper interactionMapper,
            UserFollowMapper userFollowMapper, ObjectMapper objectMapper, FeedMapping feedMapping, INotificationService notificationService,
            IUserPrivacyService privacyService, IRecommendationService recommendationService)
    {
        this.feedMapper = feedMapper;
        this.recipeMapper = recipeMapper;
        this.interactionMapper = interactionMapper;
        this.userFollowMapper = userFollowMapper;
        this.objectMapper = objectMapper;
        this.feedMapping = feedMapping;
        this.notificationService = notificationService;
        this.privacyService = privacyService;
        this.recommendationService = recommendationService;
    }

    @Override
    public List<FeedResponse> listPublic(Long userId, FeedQuery query)
    {
        return toResponses(feedMapper.selectPublicList(query), userId);
    }

    @Override
    public RecommendationPage<FeedResponse> listRecommended(Long userId, FeedQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor)
    {
        RecommendationPage<Long> page = recommendationService.recommendFeedIds(userId, query, pageNum, pageSize,
                recommendationRequestId, cursor);
        if (page.getRows().isEmpty())
        {
            return new RecommendationPage<>(Collections.emptyList(), page.getTotal(), page.getRecommendationRequestId(),
                    page.getNextCursor(), page.isHasMore());
        }
        List<FeedResponse> responses = toResponses(feedMapper.selectPublicByIds(userId, page.getRows()), userId);
        Map<Long, FeedResponse> responseById = new HashMap<>();
        for (FeedResponse response : responses) responseById.put(response.getFeedId(), response);
        List<FeedResponse> ordered = new ArrayList<>();
        for (Long feedId : page.getRows())
        {
            FeedResponse response = responseById.get(feedId);
            if (response != null) ordered.add(response);
        }
        return new RecommendationPage<>(ordered, page.getTotal(), page.getRecommendationRequestId(),
                page.getNextCursor(), page.isHasMore());
    }

    @Override
    public List<FeedResponse> listFollowing(Long userId, FeedQuery query)
    {
        return toResponses(feedMapper.selectFollowingList(userId, query), userId);
    }

    @Override
    public List<FeedResponse> listFavorites(Long userId, FeedQuery query)
    {
        return toResponses(feedMapper.selectFavoritePublicList(userId, query), userId);
    }

    @Override
    public List<FeedResponse> listLikes(Long userId, FeedQuery query)
    {
        return toResponses(feedMapper.selectLikedPublicList(userId, query), userId);
    }

    @Override
    public FeedResponse getPublic(Long userId, Long feedId)
    {
        FeedRecord feed = feedMapper.selectPublicById(feedId);
        if (feed == null)
        {
            throw new ServiceException("动态不存在或暂未公开");
        }
        recommendationService.recordContentAction(userId, BehaviorTargetType.FEED, feedId, BehaviorType.VIEW);
        return toResponses(Collections.singletonList(feed), userId).get(0);
    }

    @Override
    public List<FeedResponse> listMine(Long authorId, FeedQuery query)
    {
        return toResponses(feedMapper.selectOwnerList(authorId, query), authorId);
    }

    @Override
    public FeedResponse getMine(Long authorId, Long feedId)
    {
        FeedRecord feed = feedMapper.selectOwnerById(feedId, authorId);
        if (feed == null)
        {
            throw new ServiceException("动态不存在或无权访问");
        }
        return toResponses(Collections.singletonList(feed), authorId).get(0);
    }

    @Override
    public List<FeedTopicResponse> listHotTopics(int limit)
    {
        return feedMapper.selectHotTopics(limit);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long create(Long authorId, FeedSaveRequest request)
    {
        Feed feed = new Feed();
        feed.setAuthorId(authorId);
        feed.setAuditStatus(FeedAuditStatus.PENDING.getValue());
        feed.setVisibility(parseVisibility(request.getVisibility()));
        feed.setDelFlag(FeedDeleteFlag.NORMAL.getValue());
        feed.setLikeCount(0);
        feed.setCommentCount(0);
        applySaveRequest(feed, request);
        feedMapper.insert(feed);
        return feed.getFeedId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void resubmit(Long authorId, Long feedId, FeedSaveRequest request)
    {
        Feed feed = requireOwned(feedId, authorId);
        if (!FeedAuditStatus.REJECTED.matches(feed.getAuditStatus()))
        {
            throw new ServiceException("仅已驳回动态可以修改后重新提交");
        }
        applySaveRequest(feed, request);
        feed.setAuditStatus(FeedAuditStatus.PENDING.getValue());
        feed.setAuditBy(null);
        feed.setAuditTime(null);
        feed.setRejectReason(null);
        feed.setPublishedTime(null);
        feedMapper.updateById(feed);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteMine(Long authorId, Long feedId)
    {
        Feed feed = requireOwned(feedId, authorId);
        feed.setDelFlag(FeedDeleteFlag.DELETED.getValue());
        feedMapper.updateById(feed);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void like(Long userId, Long feedId)
    {
        FeedRecord feed = requirePublic(feedId);
        if (interactionMapper.insertIgnore(userId, ContentTargetType.FEED.getValue(), feedId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            feedMapper.increaseLikeCount(feedId);
            recommendationService.recordContentAction(userId, BehaviorTargetType.FEED, feedId, BehaviorType.LIKE);
            if (!userId.equals(feed.getAuthorId()))
            {
                notify(feed.getAuthorId(), "FEED_LIKE", "动态收获了一个赞", "你的动态收到了新的点赞", "FEED", feedId);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unlike(Long userId, Long feedId)
    {
        requirePublic(feedId);
        if (interactionMapper.deleteByUserAndTarget(userId, ContentTargetType.FEED.getValue(), feedId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            feedMapper.decreaseLikeCount(feedId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void favorite(Long userId, Long feedId)
    {
        requirePublic(feedId);
        if (interactionMapper.insertIgnore(userId, ContentTargetType.FEED.getValue(), feedId, ContentActionType.FAVORITE.getValue()) > 0)
        {
            recommendationService.recordContentAction(userId, BehaviorTargetType.FEED, feedId, BehaviorType.FAVORITE);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unfavorite(Long userId, Long feedId)
    {
        requirePublic(feedId);
        interactionMapper.deleteByUserAndTarget(userId, ContentTargetType.FEED.getValue(), feedId,
                ContentActionType.FAVORITE.getValue());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void follow(Long followerId, Long followedId)
    {
        if (followerId.equals(followedId))
        {
            throw new ServiceException("不能关注自己");
        }
        if (userFollowMapper.countUserById(followedId) == 0)
        {
            throw new ServiceException("用户不存在");
        }
        if (privacyService != null && privacyService.hasBlockedRelationship(followerId, followedId))
        {
            throw new ServiceException("双方存在黑名单关系，不能关注");
        }
        if (userFollowMapper.insertIgnore(followerId, followedId) > 0)
        {
            notify(followedId, "USER_FOLLOW", "有新用户关注了你", "有用户刚刚关注了你", "USER", followerId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unfollow(Long followerId, Long followedId)
    {
        userFollowMapper.delete(followerId, followedId);
    }

    @Override
    public List<FeedResponse> listAdmin(FeedQuery query)
    {
        return toResponses(feedMapper.selectAdminList(query), null);
    }

    @Override
    public FeedResponse getAdmin(Long feedId)
    {
        FeedRecord feed = feedMapper.selectAdminById(feedId);
        if (feed == null)
        {
            throw new ServiceException("动态不存在");
        }
        return toResponses(Collections.singletonList(feed), null).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void approve(Long operatorId, Long feedId)
    {
        Feed feed = requireActive(feedId);
        requirePending(feed);
        feed.setAuditStatus(FeedAuditStatus.APPROVED.getValue());
        feed.setAuditBy(operatorId);
        feed.setAuditTime(LocalDateTime.now());
        feed.setRejectReason(null);
        feed.setPublishedTime(LocalDateTime.now());
        feedMapper.updateById(feed);
        feedMapper.clearRejectReason(feedId);
        notifyAudit(feed.getAuthorId(), "动态审核已通过", "你的动态已通过审核", feedId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void reject(Long operatorId, Long feedId, String reason)
    {
        if (reason == null || reason.isBlank() || reason.length() > 500)
        {
            throw new ServiceException("驳回原因不能为空且不能超过500个字符");
        }
        Feed feed = requireActive(feedId);
        requirePending(feed);
        feed.setAuditStatus(FeedAuditStatus.REJECTED.getValue());
        feed.setAuditBy(operatorId);
        feed.setAuditTime(LocalDateTime.now());
        feed.setRejectReason(reason.trim());
        feed.setPublishedTime(null);
        feedMapper.updateById(feed);
        notifyAudit(feed.getAuthorId(), "动态审核未通过", "你的动态未通过审核：" + reason.trim(), feedId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void restore(Long operatorId, Long feedId)
    {
        Feed feed = requireActive(feedId);
        if (!FeedAuditStatus.REJECTED.matches(feed.getAuditStatus()))
        {
            throw new ServiceException("仅已驳回动态可以恢复");
        }
        feed.setAuditStatus(FeedAuditStatus.PENDING.getValue());
        feed.setAuditBy(operatorId);
        feed.setAuditTime(LocalDateTime.now());
        feed.setRejectReason(null);
        feed.setPublishedTime(null);
        feedMapper.updateById(feed);
        feedMapper.clearRejectReason(feedId);
        notifyAudit(feed.getAuthorId(), "动态已恢复审核", "你的动态已恢复为待审核状态", feedId);
    }

    private void applySaveRequest(Feed feed, FeedSaveRequest request)
    {
        validateRecipe(request.getRecipeId());
        feed.setRecipeId(request.getRecipeId());
        feed.setContent(request.getContent().trim());
        feed.setMediaJson(writeJson(normalize(request.getMedia())));
        feed.setTopicsJson(writeJson(normalize(request.getTopics())));
        feed.setLocation(normalizeText(request.getLocation()));
        feed.setVisibility(parseVisibility(request.getVisibility()));
    }

    private void notifyAudit(Long userId, String title, String content, Long feedId)
    {
        notify(userId, "FEED_AUDIT", title, content, "FEED", feedId);
    }

    private void notify(Long userId, String type, String title, String content, String targetType, Long targetId)
    {
        if (notificationService != null) notificationService.create(userId, type, title, content, targetType, targetId);
    }

    private void validateRecipe(Long recipeId)
    {
        if (recipeId != null && recipeMapper.selectPublicById(recipeId) == null)
        {
            throw new ServiceException("关联菜谱不存在或暂未公开");
        }
    }

    private String parseVisibility(String visibility)
    {
        if (visibility == null || visibility.isBlank())
        {
            return FeedVisibility.PUBLIC.getValue();
        }
        if (!CodeValue.contains(FeedVisibility.class, visibility))
        {
            throw new ServiceException("可见范围不合法");
        }
        return visibility;
    }

    private Feed requireOwned(Long feedId, Long authorId)
    {
        Feed feed = requireActive(feedId);
        if (!authorId.equals(feed.getAuthorId()))
        {
            throw new ServiceException("无权操作该动态");
        }
        return feed;
    }

    private Feed requireActive(Long feedId)
    {
        Feed feed = feedMapper.selectById(feedId);
        if (feed == null || !FeedDeleteFlag.NORMAL.matches(feed.getDelFlag()))
        {
            throw new ServiceException("动态不存在");
        }
        return feed;
    }

    private FeedRecord requirePublic(Long feedId)
    {
        FeedRecord feed = feedMapper.selectPublicById(feedId);
        if (feed == null)
        {
            throw new ServiceException("动态不存在或暂未公开");
        }
        return feed;
    }

    private void requirePending(Feed feed)
    {
        if (!FeedAuditStatus.PENDING.matches(feed.getAuditStatus()))
        {
            throw new ServiceException("当前动态不能审核");
        }
    }

    private List<FeedResponse> toResponses(List<FeedRecord> records, Long userId)
    {
        if (records.isEmpty())
        {
            return Collections.emptyList();
        }
        Set<Long> feedIds = new HashSet<>();
        Set<Long> authorIds = new HashSet<>();
        for (FeedRecord record : records)
        {
            feedIds.add(record.getFeedId());
            authorIds.add(record.getAuthorId());
        }
        Set<Long> likedIds = selectInteractionIds(userId, ContentTargetType.FEED, ContentActionType.LIKE, feedIds);
        Set<Long> favoriteIds = selectInteractionIds(userId, ContentTargetType.FEED, ContentActionType.FAVORITE, feedIds);
        Set<Long> followedIds = selectFollowedIds(userId, authorIds);
        List<FeedResponse> responses = new ArrayList<>(records.size());
        for (FeedRecord record : records)
        {
            responses.add(toResponse(record, likedIds, favoriteIds, followedIds));
        }
        return responses;
    }

    private FeedResponse toResponse(FeedRecord record, Set<Long> likedIds, Set<Long> favoriteIds, Set<Long> followedIds)
    {
        FeedResponse response = feedMapping.toResponse(record);
        response.setMedia(readJson(record.getMediaJson()));
        response.setTopics(readJson(record.getTopicsJson()));
        response.setLiked(likedIds.contains(record.getFeedId()));
        response.setFavorited(favoriteIds.contains(record.getFeedId()));
        response.setFollowing(followedIds.contains(record.getAuthorId()));
        if (record.getRecipeId() != null && record.getRecipeTitle() != null)
        {
            response.setRecipe(feedMapping.toRecipeResponse(record));
        }
        return response;
    }

    private Set<Long> selectInteractionIds(Long userId, ContentTargetType targetType, ContentActionType actionType,
            Set<Long> targetIds)
    {
        if (userId == null || targetIds.isEmpty())
        {
            return Collections.emptySet();
        }
        return interactionMapper.selectTargetIds(userId, targetType.getValue(), actionType.getValue(), targetIds);
    }

    private Set<Long> selectFollowedIds(Long userId, Set<Long> authorIds)
    {
        if (userId == null || authorIds.isEmpty())
        {
            return Collections.emptySet();
        }
        return userFollowMapper.selectFollowedIds(userId, authorIds);
    }

    private List<String> normalize(List<String> values)
    {
        if (values == null || values.isEmpty())
        {
            return Collections.emptyList();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values)
        {
            if (value != null && !value.isBlank())
            {
                normalized.add(value.trim());
            }
        }
        return new ArrayList<>(normalized);
    }

    private String normalizeText(String value)
    {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String writeJson(List<String> values)
    {
        try
        {
            return objectMapper.writeValueAsString(values);
        }
        catch (JsonProcessingException exception)
        {
            throw new ServiceException("动态数据处理失败");
        }
    }

    private List<String> readJson(String json)
    {
        if (json == null || json.isBlank())
        {
            return Collections.emptyList();
        }
        try
        {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        }
        catch (JsonProcessingException exception)
        {
            throw new ServiceException("动态数据格式错误");
        }
    }
}
