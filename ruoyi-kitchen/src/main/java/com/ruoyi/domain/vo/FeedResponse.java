package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/** 用户端或管理端动态响应。 */
@Getter
@Setter
public class FeedResponse
{
    private Long feedId;
    private Long authorId;
    private String authorName;
    private String authorAvatar;
    private String content;
    private List<String> media;
    private List<String> topics;
    private String location;
    private String visibility;
    private String auditStatus;
    private String rejectReason;
    private Integer likeCount;
    private Integer commentCount;
    private Boolean liked;
    private Boolean favorited;
    private Boolean following;
    private FeedRecipeResponse recipe;
    private LocalDateTime publishedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
