package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableSupport;
import com.ruoyi.domain.dto.RecommendationBehaviorBatchRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.domain.vo.RecommendationTableDataInfo;
import com.ruoyi.domain.vo.RecipeResponse;
import com.ruoyi.service.IRecommendationService;
import com.ruoyi.service.IRecipeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 用户端推荐和行为采集接口。 */
@Tag(name = "用户端个性化推荐")
@RestController
@RequestMapping("/kitchen/recommendations")
@RequiredArgsConstructor
@Validated
public class RecommendationController extends BaseController
{
    private final IRecommendationService recommendationService;
    private final IRecipeService recipeService;

    @Operation(summary = "上报推荐行为", description = "用户身份由登录态确定，单次最多上报50条。")
    @PostMapping("/behaviors")
    public AjaxResult recordBehaviors(@Valid @RequestBody RecommendationBehaviorBatchRequest request)
    {
        recommendationService.recordBehaviors(AppSecurityUtils.getAppUserId(), request);
        return success();
    }

    @Operation(summary = "查询首页推荐菜谱", description = "首次请求不传recommendationRequestId和cursor；换一批时回传响应中的recommendationRequestId与nextCursor。")
    @GetMapping("/recipes")
    public RecommendationTableDataInfo<RecipeResponse> recipes(@Valid RecipeQuery query,
            @RequestParam(required = false) String recommendationRequestId,
            @RequestParam(required = false) @Min(value = 0, message = "推荐游标不能小于0") Integer cursor)
    {
        int pageNum = TableSupport.getPageDomain().getPageNum();
        int pageSize = TableSupport.getPageDomain().getPageSize();
        RecommendationPage<RecipeResponse> page = recipeService.listRecommended(AppSecurityUtils.getAppUserId(), query, pageNum, pageSize,
                recommendationRequestId, cursor);
        return new RecommendationTableDataInfo<>(page);
    }
}
