package com.ruoyi.user_controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.BannerMoveRequest;
import com.ruoyi.domain.dto.BannerSaveRequest;
import com.ruoyi.domain.dto.BannerStatusRequest;
import com.ruoyi.enums.banner.BannerMoveDirection;
import com.ruoyi.service.IBannerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 管理端轮播图接口。 */
@Tag(name = "管理端轮播图")
@RestController
@RequestMapping("/kitchen/admin/banners")
@Validated
@RequiredArgsConstructor
public class BannerAdminController extends BaseController
{
    private final IBannerService bannerService;

    @Operation(summary = "查询轮播图列表")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:list')")
    @GetMapping
    public AjaxResult list()
    {
        return success(bannerService.listAdmin());
    }

    @Operation(summary = "查询轮播图详情")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:query')")
    @GetMapping("/{bannerId}")
    public AjaxResult detail(@Parameter(required = true) @PathVariable @Positive Long bannerId)
    {
        return success(bannerService.getAdmin(bannerId));
    }

    @Operation(summary = "新增轮播图")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:add')")
    @PostMapping
    @Log(title = "轮播图", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody BannerSaveRequest request)
    {
        AjaxResult result = success();
        result.put("bannerId", bannerService.create(request));
        return result;
    }

    @Operation(summary = "编辑轮播图")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:edit')")
    @PutMapping("/{bannerId}")
    @Log(title = "轮播图", businessType = BusinessType.UPDATE)
    public AjaxResult update(@Parameter(required = true) @PathVariable @Positive Long bannerId,
            @Valid @RequestBody BannerSaveRequest request)
    {
        bannerService.update(bannerId, request);
        return success();
    }

    @Operation(summary = "修改轮播图上下架状态")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:edit')")
    @PutMapping("/{bannerId}/status")
    @Log(title = "轮播图上下架", businessType = BusinessType.UPDATE)
    public AjaxResult changeStatus(@Parameter(required = true) @PathVariable @Positive Long bannerId,
            @Valid @RequestBody BannerStatusRequest request)
    {
        bannerService.changeStatus(bannerId, request.getStatus());
        return success();
    }

    @Operation(summary = "上移或下移轮播图")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:edit')")
    @PutMapping("/{bannerId}/position")
    @Log(title = "轮播图排序", businessType = BusinessType.UPDATE)
    public AjaxResult move(@Parameter(required = true) @PathVariable @Positive Long bannerId,
            @Valid @RequestBody BannerMoveRequest request)
    {
        bannerService.move(bannerId, BannerMoveDirection.valueOf(request.getDirection()));
        return success();
    }

    @Operation(summary = "删除轮播图")
    @PreAuthorize("@ss.hasPermi('kitchen:banner:remove')")
    @DeleteMapping("/{bannerId}")
    @Log(title = "轮播图", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(required = true) @PathVariable @Positive Long bannerId)
    {
        bannerService.delete(bannerId);
        return success();
    }

    @Operation(summary = "上传轮播图片", description = "仅支持JPG/JPEG/PNG，单张不超过2MB，建议尺寸750×330px。")
    @PreAuthorize("@ss.hasAnyPermi('kitchen:banner:add,kitchen:banner:edit')")
    @PostMapping("/image")
    public AjaxResult uploadImage(@RequestParam("file") MultipartFile file)
    {
        return success(bannerService.uploadImage(file));
    }
}
