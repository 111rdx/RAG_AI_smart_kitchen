package com.mashang.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
public class MsFeedDetail {

    @Schema(description = "动态内容")
    private String content;

    @Schema(description = "图片")
    private String mediaJson;

    @Schema(description = "标签")
    private String topicsJson;

    @Schema(description = "点赞数")
    private Long likeCount;

    @Schema(description = "评论数")
    private Long commentCount;

    @Schema(description = "发布时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date updateTime;



    @Schema(description = "用户昵称")
    private String nickName;


    @Schema(description = "菜谱标题")
    private String title;


    @Schema(description = "评论用户昵称")
    private String commentNickName;

    @Schema(description = "评论内容")
    private String commentContent;

    @Schema(description = "评论点赞数")
    private Long commentLikeCount;

    @Schema(description = "评论发布时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date commentCreateTime;

    @Schema(description = "评论分级参数")
    private Long parentCommentId;
}
