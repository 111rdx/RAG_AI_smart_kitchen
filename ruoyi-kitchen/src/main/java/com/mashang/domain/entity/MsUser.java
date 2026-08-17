package com.mashang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.util.Date;

@Data
public class MsUser {

    @TableId(type = IdType.AUTO)
    private Long userId;

    private String userName;

    private String nickName;

    private String phonenumber;

    private String password;

    private String avatar;

    private String sex;

    private String region;

    private String signature;

    private Long workCount;

    private Long fansCount;

    private Long collectCount;

    private Long likeCount;

    private String status;

    private String loginIp;

    private Date loginDate;

    private String createBy;

    private Date createTime;

    private String updateBy;

    private Date updateTime;

    private String remark;

    private String delFlag;
}
