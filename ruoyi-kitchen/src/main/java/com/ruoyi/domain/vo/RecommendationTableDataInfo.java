package com.ruoyi.domain.vo;

import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.core.page.TableDataInfo;

import java.util.List;

/** 带稳定批次游标的推荐分页响应。 */
public class RecommendationTableDataInfo<T> extends TableDataInfo<List<T>>
{
    private static final long serialVersionUID = 1L;

    private final String recommendationRequestId;
    private final Integer nextCursor;
    private final boolean hasMore;

    public RecommendationTableDataInfo(RecommendationPage<T> page)
    {
        super(page.getRows(), page.getTotal());
        setCode(HttpStatus.SUCCESS);
        setMsg("查询成功");
        this.recommendationRequestId = page.getRecommendationRequestId();
        this.nextCursor = page.getNextCursor();
        this.hasMore = page.isHasMore();
    }

    public String getRecommendationRequestId()
    {
        return recommendationRequestId;
    }

    public Integer getNextCursor()
    {
        return nextCursor;
    }

    public boolean isHasMore()
    {
        return hasMore;
    }
}
