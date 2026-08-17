package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 推荐召回阶段使用的轻量候选记录。 */
@Getter
@Setter
public class RecommendationCandidateRecord
{
    private Long targetId;
    private Long authorId;
    private Long categoryId;
    private String labelsJson;
    private String searchText;
    private LocalDateTime publishedTime;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;
}
