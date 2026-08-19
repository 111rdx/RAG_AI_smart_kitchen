package com.ruoyi.service;

import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.RecommendationBehaviorBatchRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.enums.recommendation.BehaviorTargetType;
import com.ruoyi.enums.recommendation.BehaviorType;

/** 个性化内容推荐服务。 */
public interface IRecommendationService
{
    void recordBehaviors(Long userId, RecommendationBehaviorBatchRequest request);

    void recordContentAction(Long userId, BehaviorTargetType targetType, Long targetId, BehaviorType behaviorType);

    RecommendationPage<Long> recommendRecipeIds(Long userId, RecipeQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor);

    RecommendationPage<Long> recommendFeedIds(Long userId, FeedQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor);

    int clearExpiredBehaviors();
}
