package com.ruoyi.manage_controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.domain.entity.AiModelConfig;
import com.ruoyi.service.IAiModelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "AI模型配置")
@RestController
@RequestMapping("/aiModel")
@RequiredArgsConstructor
public class AiModelConfigController extends BaseController {

    private final IAiModelConfigService aiModelConfigService;

    @Operation(summary = "查询所有模型配置")
    @GetMapping("/list")
    public AjaxResult list() {
        List<AiModelConfig> list = aiModelConfigService.getModelList();
        return AjaxResult.success(list);
    }

    @Operation(summary = "新增模型配置")
    @PostMapping("/add")
    public AjaxResult add(@RequestBody AiModelConfig modelConfig) {
        return toAjax(aiModelConfigService.addModel(modelConfig));
    }

    @Operation(summary = "编辑模型配置")
    @PutMapping("/update")
    public AjaxResult update(@RequestBody AiModelConfig modelConfig) {
        return toAjax(aiModelConfigService.updateModel(modelConfig));
    }

    @Operation(summary = "启用模型（同类型其他模型自动禁用）")
    @PutMapping("/enable/{modelId}")
    public AjaxResult enable(@Parameter(description = "模型ID") @PathVariable Long modelId) {
        return toAjax(aiModelConfigService.enableModel(modelId));
    }

    @Operation(summary = "删除模型配置")
    @DeleteMapping("/{modelId}")
    public AjaxResult delete(@Parameter(description = "模型ID") @PathVariable Long modelId) {
        return toAjax(aiModelConfigService.removeById(modelId));
    }

    @Operation(summary = "测试模型连接")
    @PostMapping("/test/{modelId}")
    public AjaxResult test(@Parameter(description = "模型ID") @PathVariable Long modelId) {
        boolean ok = aiModelConfigService.testConnection(modelId);
        if (ok) {
            return AjaxResult.success("连接成功");
        }
        return AjaxResult.error("连接失败，请检查地址和网络");
    }

    @Operation(summary = "测试模型对话（Prompt测试）")
    @PostMapping("/test-prompt/{modelId}")
    public AjaxResult testPrompt(
            @Parameter(description = "模型ID") @PathVariable Long modelId,
            @Parameter(description = "测试消息内容") @RequestParam String message) {
        try {
            String response = aiModelConfigService.testPrompt(modelId, message);
            Map<String, Object> result = new HashMap<>();
            result.put("response", response);
            result.put("modelId", modelId);
            return AjaxResult.success(result);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "查询当前启用的模型")
    @GetMapping("/active")
    public AjaxResult getActive() {
        AiModelConfig active = aiModelConfigService.getActiveModel();
        return AjaxResult.success(active);
    }

    @Operation(summary = "按类型查询启用的模型")
    @GetMapping("/active/{modelType}")
    public AjaxResult getActiveByType(
            @Parameter(description = "模型类型（聊天模型/识图模型）") @PathVariable String modelType) {
        AiModelConfig active = aiModelConfigService.getActiveModelByType(modelType);
        return AjaxResult.success(active);
    }

    @Operation(summary = "查询模型使用统计")
    @GetMapping("/usage/{modelId}")
    public AjaxResult usage(@Parameter(description = "模型ID") @PathVariable Long modelId) {
        return AjaxResult.success(aiModelConfigService.getUsageStatistics(modelId));
    }
}
