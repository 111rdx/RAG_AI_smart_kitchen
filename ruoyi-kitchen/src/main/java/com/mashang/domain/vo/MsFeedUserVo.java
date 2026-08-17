package com.mashang.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
public class MsFeedUserVo {
    @Schema(description = "动态内容")
    private String content;

    @Schema(description = "图片")
    private String mediaJson;

    @Schema(description = "审核状态")
    private String auditStatus;

    @Schema(description = "点赞数")
    private Long likeCount;

    @Schema(description = "评论数")
    private Long commentCount;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;

    @Schema(description = "用户昵称")
    private String nickName;
}
