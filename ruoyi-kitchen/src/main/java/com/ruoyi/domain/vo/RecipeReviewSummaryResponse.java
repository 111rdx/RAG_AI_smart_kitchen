package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeReviewSummaryResponse
{
    private Long pendingCount;
    private Long approvedCount;
    private Long rejectedCount;
    private Long totalReviewedCount;
    private Double approvalRate;
}
