package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsRecipeUserVo {
    @Schema(description = "菜谱Id")
    private Long recipeId;

    @Schema(description = "菜谱难度")
    private String difficulty;

    @Schema(description = "烹饪时长")
    private Integer cookMinutes;

    @Schema(description = "点赞数")
    private Integer likeCount;

    @Schema(description = "菜谱标题")
    private String title;

    @Schema(description = "封面图片")
    private String coverUrl;
}
