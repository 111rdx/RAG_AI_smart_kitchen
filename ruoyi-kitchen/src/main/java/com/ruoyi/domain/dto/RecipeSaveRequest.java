package com.ruoyi.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class RecipeSaveRequest
{
    private Long categoryId;

    @Size(max = 100, message = "菜谱标题不能超过100个字符")
    private String title;

    @Size(max = 500, message = "封面地址不能超过500个字符")
    private String coverUrl;

    @Size(max = 500, message = "菜谱简介不能超过500个字符")
    private String summary;

    private String difficulty;
    private Integer cookMinutes;
    private Integer servings;

    @Valid
    private List<RecipeIngredientRequest> ingredients;

    @Valid
    private List<RecipeStepRequest> steps;

    private List<@Size(max = 30, message = "标签不能超过30个字符") String> tags;

    @Size(max = 10000, message = "烹饪小贴士不能超过10000个字符")
    private String tips;

    /** 仅供后台新增或更新已审核菜谱时使用。 */
    private String publishStatus;
}
