package com.mashang.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsFeedCreate {

    @Schema(description = "用户Id")
    private Long authorId;

    @Schema(description = "动态内容")
    private String content;

    @Schema(description = "图片地址")
    private String mediaJson;

    @Schema(description = "标签")
    private String topicsJson;

    @Schema(description = "关联菜谱Id")
    private Long recipeId;

    @Schema(description = "所在位置")
    private String location;

    @Schema(description = "可见范围")
    private String visibility;

    @Schema(description = "提醒谁看Id")
    private Long remindId;
}
