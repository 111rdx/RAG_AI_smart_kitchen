package com.mashang.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class MsUserDetail {
    @Schema(description = "用户Id")
    private Long userId;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "电话号码")
    private String phonenumber;

    @Schema(description = "作品数")
    private Long workCount;

    @Schema(description = "粉丝数")
    private Long fansCount;

    @Schema(description = "获赞数")
    private Long likeCount;

    @Schema(description = "收藏数")
    private Long collectCount;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;

    @Schema(description = "性别")
    private String sex;

    @Schema(description = "地区")
    private String region;

    @Schema(description = "签名")
    private String signature;

    @Schema(description = "封禁状态")
    private String status;

    @Schema(description = "最近动态")
    private List<String> recentActivities;

}
