package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** 发布或重新提交动态请求。 */
@Getter
@Setter
public class FeedSaveRequest
{
    @NotBlank(message = "动态正文不能为空")
    @Size(max = 500, message = "动态正文不能超过500个字符")
    private String content;

    @Size(max = 9, message = "动态图片最多9张")
    private List<@NotBlank(message = "图片地址不能为空") @Size(max = 500, message = "图片地址过长") String> media;

    @Size(max = 5, message = "动态话题最多5个")
    private List<@NotBlank(message = "话题不能为空") @Size(max = 50, message = "话题不能超过50个字符") String> topics;

    @Positive(message = "关联菜谱ID必须为正整数")
    private Long recipeId;

    @Size(max = 100, message = "位置不能超过100个字符")
    private String location;

    /** 可见范围：0公开，1仅自己可见。 */
    private String visibility;
}
