package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 动态查询的持久层记录，保留 JSON 原始字段供服务层转换。 */
@Getter
@Setter
public class FeedRecord
{
    private Long feedId;
    private Long authorId;
    private String authorName;
    private String authorAvatar;
    private Long recipeId;
    private Long recipeCategoryId;
    private String recipeTitle;
    private String recipeCoverUrl;
    private String recipeDifficulty;
    private Integer recipeCookMinutes;
    private String content;
    private String mediaJson;
    private String topicsJson;
    private String location;
    private String visibility;
    private String auditStatus;
    private String rejectReason;
    private Integer likeCount;
    private Integer commentCount;
    private LocalDateTime publishedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
