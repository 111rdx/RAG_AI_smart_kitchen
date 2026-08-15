package com.ruoyi.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

/** 推荐排序后的分页结果。 */
@Getter
@AllArgsConstructor
public class RecommendationPage<T>
{
    private final List<T> rows;
    private final long total;
}
