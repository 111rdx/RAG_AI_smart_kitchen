package com.ruoyi.manage_controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.domain.entity.AiChatLog;
import com.ruoyi.service.IAiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/system/aiChat/log")
@Tag(name = "AI对话日志管理")
public class AiChatLogManageController {

    @Resource
    private IAiChatService aiChatService;

    @Operation(summary = "对话日志列表（管理后台）")
    @GetMapping("/list")
    public AjaxResult list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer markStatus) {
        Map<String, Object> result = aiChatService.getLogList(pageNum, pageSize, keyword, markStatus, null);
        return AjaxResult.success(result);
    }

    @Operation(summary = "对话日志详情（管理后台）")
    @GetMapping("/{logId}")
    public AjaxResult detail(@PathVariable Long logId) {
        Map<String, Object> log = aiChatService.getLogDetailWithUserName(logId, null);
        return log != null ? AjaxResult.success(log) : AjaxResult.error("记录不存在");
    }

    @Operation(summary = "标记对话（管理后台）")
    @PutMapping("/{logId}/mark")
    public AjaxResult markLog(@PathVariable Long logId, @RequestParam Integer markStatus) {
        LambdaUpdateWrapper<AiChatLog> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AiChatLog::getLogId, logId)
                .set(AiChatLog::getMarkStatus, markStatus);
        boolean ok = aiChatService.update(wrapper);
        return ok ? AjaxResult.success() : AjaxResult.error("标记失败");
    }

    @Operation(summary = "对话统计（管理后台）")
    @GetMapping("/statistics")
    public AjaxResult statistics() {
        Map<String, Object> result = aiChatService.getStatistics(null);
        return AjaxResult.success(result);
    }

    @Operation(summary = "删除对话记录（管理后台）")
    @DeleteMapping("/{logId}")
    public AjaxResult delete(@PathVariable Long logId) {
        boolean ok = aiChatService.removeById(logId);
        return ok ? AjaxResult.success() : AjaxResult.error("删除失败");
    }
}
