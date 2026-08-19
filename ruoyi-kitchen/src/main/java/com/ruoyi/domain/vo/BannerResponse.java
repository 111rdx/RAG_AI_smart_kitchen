package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 轮播图响应。 */
@Getter
@Setter
public class BannerResponse
{
    private Long bannerId;
    private String title;
    private String subtitle;
    private String imageUrl;
    private String linkType;
    private String linkTarget;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer sortNo;
    private String status;
    private Long showCount;
    private Long clickCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
