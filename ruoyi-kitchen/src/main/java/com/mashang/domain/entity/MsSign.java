package com.mashang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.util.Date;

@Data
public class MsSign {

    @TableId(type = IdType.AUTO)
    private Long signId;

    private Long userId;

    private Long recipeId;

    private Date signDate;

    private Date signTime;

    private String signText;

    private Long continuousDays;

    private String createBy;

    private Date createTime;

    private String updateBy;

    private Date updateTime;

    private String delFlag;
}
