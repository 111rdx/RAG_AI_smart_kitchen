package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 创建动态评论或回复请求。 */
@Getter
@Setter
public class FeedCommentRequest
{
    @NotBlank(message = "评论内容不能为空")
    @Size(max = 500, message = "评论内容不能超过500个字符")
    private String content;

    @Positive(message = "被回复评论ID必须为正整数")
    private Long replyCommentId;
}
