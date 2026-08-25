package com.ruoyi.manage_controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.domain.entity.FoodRecognition;
import com.ruoyi.mapper.AiImageMapper;
import com.ruoyi.service.IAiImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/system/aiImage/log")
@Tag(name = "AI识图日志管理")
public class AiImageLogController {

    @Resource
    private AiImageMapper aiImageMapper;

    @Resource
    private IAiImageService aiImageService;

    @Operation(summary = "识图日志列表（管理后台）")
    @GetMapping("/list")
    public AjaxResult list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {

        Page<Map<String, Object>> page = new Page<>(pageNum, pageSize);
        var result = aiImageMapper.selectLogPage(page, keyword, status);

        Map<String, Object> map = new HashMap<>();
        map.put("rows", result.getRecords());
        map.put("total", result.getTotal());
        return AjaxResult.success(map);
    }

    @Operation(summary = "识图日志详情（管理后台）")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        Map<String, Object> log = aiImageMapper.selectLogById(id);
        return log != null ? AjaxResult.success(log) : AjaxResult.error("记录不存在");
    }

    @Operation(summary = "识图统计（管理后台）")
    @GetMapping("/statistics")
    public AjaxResult statistics() {
        Map<String, Object> today = aiImageMapper.selectTodayStatistics();

        long total = aiImageService.count(new LambdaQueryWrapper<>());
        long success = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getStatus, 1));
        long failed = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getStatus, 2));
        long unrecognized = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getStatus, 3));

        Map<String, Object> map = new HashMap<>();
        map.put("total", total);
        map.put("success", success);
        map.put("failed", failed);
        map.put("unrecognized", unrecognized);
        map.put("todayTotal", today != null ? today.get("total") : 0);
        map.put("todaySuccess", today != null ? today.get("success") : 0);
        map.put("todayFailed", today != null ? today.get("failed") : 0);
        map.put("todayUnrecognized", today != null ? today.get("unrecognized") : 0);
        return AjaxResult.success(map);
    }

    @Operation(summary = "删除识图记录（管理后台）")
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable Long id) {
        boolean ok = aiImageService.removeById(id);
        return ok ? AjaxResult.success() : AjaxResult.error("删除失败");
    }
}
