package com.ruoyi.domain.vo;

import lombok.Getter;

import java.util.List;

/** 推荐排序后的分页结果。 */
@Getter
public class RecommendationPage<T>
{
    private final List<T> rows;
    private final long total;
    private final String recommendationRequestId;
    private final Integer nextCursor;
    private final boolean hasMore;

    public RecommendationPage(List<T> rows, long total)
    {
        this(rows, total, null, null, false);
    }

    public RecommendationPage(List<T> rows, long total, String recommendationRequestId, Integer nextCursor,
            boolean hasMore)
    {
        this.rows = rows;
        this.total = total;
        this.recommendationRequestId = recommendationRequestId;
        this.nextCursor = nextCursor;
        this.hasMore = hasMore;
    }
}
