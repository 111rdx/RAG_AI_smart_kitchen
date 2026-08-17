package com.ruoyi.service;

import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.FeedSaveRequest;
import com.ruoyi.domain.vo.FeedResponse;
import com.ruoyi.domain.vo.FeedTopicResponse;
import com.ruoyi.domain.vo.RecommendationPage;

import java.util.List;

public interface IFeedService
{
    List<FeedResponse> listPublic(Long userId, FeedQuery query);

    RecommendationPage<FeedResponse> listRecommended(Long userId, FeedQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor);

    List<FeedResponse> listFollowing(Long userId, FeedQuery query);

    List<FeedResponse> listFavorites(Long userId, FeedQuery query);

    List<FeedResponse> listLikes(Long userId, FeedQuery query);

    FeedResponse getPublic(Long userId, Long feedId);

    List<FeedResponse> listMine(Long authorId, FeedQuery query);

    FeedResponse getMine(Long authorId, Long feedId);

    List<FeedTopicResponse> listHotTopics(int limit);

    Long create(Long authorId, FeedSaveRequest request);

    void resubmit(Long authorId, Long feedId, FeedSaveRequest request);

    void deleteMine(Long authorId, Long feedId);

    void like(Long userId, Long feedId);

    void unlike(Long userId, Long feedId);

    void favorite(Long userId, Long feedId);

    void unfavorite(Long userId, Long feedId);

    void follow(Long followerId, Long followedId);

    void unfollow(Long followerId, Long followedId);

    List<FeedResponse> listAdmin(FeedQuery query);

    FeedResponse getAdmin(Long feedId);

    void approve(Long operatorId, Long feedId);

    void reject(Long operatorId, Long feedId, String reason);

    void restore(Long operatorId, Long feedId);
}
