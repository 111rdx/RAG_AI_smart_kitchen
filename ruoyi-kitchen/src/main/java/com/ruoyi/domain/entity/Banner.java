package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 首页轮播图实体。 */
@Getter
@Setter
@TableName("ms_banner")
public class Banner
{
    @TableId(value = "banner_id", type = IdType.AUTO)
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
