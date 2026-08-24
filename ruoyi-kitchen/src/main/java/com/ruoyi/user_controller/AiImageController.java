package com.ruoyi.user_controller;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.common.utils.file.MimeTypeUtils;
import com.ruoyi.domain.entity.AiModelConfig;
import com.ruoyi.domain.entity.FoodRecognition;
import com.ruoyi.domain.vo.FoodRecognitionVO;
import com.ruoyi.service.ChatModelFactory;
import com.ruoyi.service.IAiImageService;
import com.ruoyi.service.IAiModelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("/aiImage")
@Tag(name = "AI图片识别")
public class AiImageController {

    private final ChatClient defaultChatClient;
    private final IAiImageService aiImageService;
    private final ChatModelFactory chatModelFactory;
    private final IAiModelConfigService aiModelConfigService;

    private static final String PROMPT_TEXT =
            "请分析这张食物图片，并返回JSON格式：\n" +
            "{\"name\":\"食物名称\",\"calories\":卡路里数值," +
            "\"protein\":蛋白质克数,\"fat\":脂肪克数,\"carbs\":碳水克数," +
            "\"fiber\":膳食纤维克数,\"confidence\":置信度0到100," +
            "\"healthTip\":\"健康提示\"}\n" +
            "只返回JSON，不要其他内容。";

    public AiImageController(ChatClient.Builder chatClientBuilder,
                             IAiImageService aiImageService,
                             ChatModelFactory chatModelFactory,
                             IAiModelConfigService aiModelConfigService) {
        this.defaultChatClient = chatClientBuilder.build();
        this.aiImageService = aiImageService;
        this.chatModelFactory = chatModelFactory;
        this.aiModelConfigService = aiModelConfigService;
    }

    private ChatClient getVisionChatClient() {
        try {
            AiModelConfig active = aiModelConfigService.getActiveModelByType("识图模型");
            if (active != null && active.getBaseUrl() != null && active.getModel() != null) {
                log.info("使用识图模型: {} ({})", active.getModelName(), active.getModel());
                return chatModelFactory.createChatClient(active);
            }
        } catch (Exception e) {
            log.warn("获取识图模型失败，使用默认模型", e);
        }
        return defaultChatClient;
    }

    private Long getCurrentUserId() {
        Long userId = AppSecurityUtils.getAppUserId();
        return userId != null ? userId : -1L;
    }

    @Operation(summary = "AI识别热量（同步）")
    @PostMapping("/recognize")
    @Transactional
    public AjaxResult recognizeImage(@RequestParam("file") MultipartFile file) {
        try {
            Long userId = AppSecurityUtils.getAppUserId();

            String imageUrl = null;
            try {
                imageUrl = FileUploadUtils.upload(RuoYiConfig.getProfile() + "/aiImage", file, MimeTypeUtils.IMAGE_EXTENSION);
            } catch (Exception e) {
                log.warn("图片保存失败，继续执行AI识别", e);
            }

            ByteArrayResource imageResource = new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            };

            MediaType mediaType = MediaTypeFactory.getMediaType(imageResource)
                    .orElse(MediaType.IMAGE_JPEG);

            UserMessage userMessage = new UserMessage(PROMPT_TEXT,
                    List.of(new Media(mediaType, imageResource)));

            ChatClient chatClient = getVisionChatClient();
            String content = chatClient.prompt()
                    .messages(userMessage)
                    .call()
                    .content();

            JSONObject json = JSON.parseObject(extractJson(content));
            String foodName = json.getString("name");
            Integer calories = json.getInteger("calories");
            Double protein = json.getDouble("protein");
            Double fat = json.getDouble("fat");
            Double carbs = json.getDouble("carbs");
            Double fiber = json.getDouble("fiber");
            Double confidence = json.getDouble("confidence");
            String healthTip = json.getString("healthTip");

            FoodRecognition record = new FoodRecognition();
            record.setUserId(userId);
            record.setImageName(file.getOriginalFilename());
            record.setImageUrl(imageUrl);
            record.setFoodName(foodName);
            record.setCalories(calories);
            record.setProtein(protein);
            record.setFat(fat);
            record.setCarbs(carbs);
            record.setFiber(fiber);
            record.setConfidence(confidence);
            record.setHealthTip(healthTip);
            record.setResultJson(content);
            record.setStatus(1);
            aiImageService.save(record);

            return AjaxResult.success(buildVO(record));

        } catch (IOException e) {
            log.error("图片读取失败", e);
            return AjaxResult.error("图片读取失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("识别失败", e);
            return AjaxResult.error("识别失败: " + e.getMessage());
        }
    }

    @Operation(summary = "AI识别热量（流式）")
    @PostMapping(value = "/recognize-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Anonymous
    public ResponseEntity<?> recognizeImageStream(@RequestParam("file") MultipartFile file) {
        try {
            Long userIdTemp;
            try {
                userIdTemp = AppSecurityUtils.getAppUserId();
            } catch (Exception e) {
                userIdTemp = -1L;
            }
            final Long userId = getCurrentUserId();

            String imageUrlTemp = null;
            try {
                imageUrlTemp = FileUploadUtils.upload(RuoYiConfig.getProfile() + "/aiImage", file, MimeTypeUtils.IMAGE_EXTENSION);
            } catch (Exception e) {
                log.warn("图片保存失败，继续执行AI识别", e);
            }
            final String imageUrl = imageUrlTemp;

            ByteArrayResource imageResource = new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            };

            MediaType mediaType = MediaTypeFactory.getMediaType(imageResource)
                    .orElse(MediaType.IMAGE_JPEG);

            UserMessage userMessage = new UserMessage(PROMPT_TEXT,
                    List.of(new Media(mediaType, imageResource)));

            StringBuilder fullContent = new StringBuilder();
            ChatClient chatClient = getVisionChatClient();

            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_EVENT_STREAM)
                    .body(chatClient.prompt()
                            .messages(userMessage)
                            .stream()
                            .content()
                            .doOnNext(chunk -> {
                                if (chunk != null) {
                                    fullContent.append(chunk);
                                }
                            })
                            .doOnComplete(() -> {
                                try {
                                    if (fullContent.length() > 0) {
                                        String jsonStr = extractJson(fullContent.toString());
                                        JSONObject json = JSON.parseObject(jsonStr);
                                        String foodName = json.getString("name");
                                        Integer calories = json.getInteger("calories");
                                        Double protein = json.getDouble("protein");
                                        Double fat = json.getDouble("fat");
                                        Double carbs = json.getDouble("carbs");
                                        Double fiber = json.getDouble("fiber");
                                        Double confidence = json.getDouble("confidence");
                                        String healthTip = json.getString("healthTip");

                                        FoodRecognition record = new FoodRecognition();
                                        record.setUserId(userId);
                                        record.setImageName(file.getOriginalFilename());
                                        record.setImageUrl(imageUrl);
                                        record.setFoodName(foodName);
                                        record.setCalories(calories);
                                        record.setProtein(protein);
                                        record.setFat(fat);
                                        record.setCarbs(carbs);
                                        record.setFiber(fiber);
                                        record.setConfidence(confidence);
                                        record.setHealthTip(healthTip);
                                        record.setResultJson(fullContent.toString());
                                        record.setStatus(1);
                                        aiImageService.save(record);

                                        log.info("流式识别完成并保存，userId: {}, foodName: {}", userId, foodName);
                                    }
                                } catch (Exception e) {
                                    log.error("保存识别记录失败", e);
                                }
                            })
                            .doOnError(e -> log.error("流式识别失败", e)));

        } catch (IOException e) {
            log.error("图片读取失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("图片读取失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("识别失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("识别失败: " + e.getMessage());
        }
    }

    @Operation(summary = "查询识别记录")
    @GetMapping("/record/{id}")
    public AjaxResult getRecord(@PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        FoodRecognition record = aiImageService.lambdaQuery()
                .eq(FoodRecognition::getId, id)
                .eq(FoodRecognition::getUserId, userId)
                .one();

        if (record == null) {
            return AjaxResult.error("记录不存在");
        }

        return AjaxResult.success(buildVO(record));
    }

    @Operation(summary = "查询识别历史")
    @GetMapping("/history")
    public AjaxResult getHistory(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {

        Long userId = SecurityUtils.getUserId();
        Page<FoodRecognition> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<FoodRecognition> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FoodRecognition::getUserId, userId);
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.like(FoodRecognition::getFoodName, keyword);
        }
        if (status != null) {
            wrapper.eq(FoodRecognition::getStatus, status);
        }
        wrapper.orderByDesc(FoodRecognition::getCreateTime);
        Page<FoodRecognition> result = aiImageService.page(page, wrapper);

        Map<String, Object> map = new HashMap<>();
        map.put("rows", result.getRecords().stream().map(this::buildVO).toList());
        map.put("total", result.getTotal());
        return AjaxResult.success(map);
    }

    @Operation(summary = "识图统计")
    @GetMapping("/statistics")
    public AjaxResult getStatistics() {
        Long userId = SecurityUtils.getUserId();

        long total = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getUserId, userId));
        long success = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getUserId, userId)
                .eq(FoodRecognition::getStatus, 1));
        long failed = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getUserId, userId)
                .eq(FoodRecognition::getStatus, 2));
        long unrecognized = aiImageService.count(new LambdaQueryWrapper<FoodRecognition>()
                .eq(FoodRecognition::getUserId, userId)
                .eq(FoodRecognition::getStatus, 3));

        Map<String, Object> map = new HashMap<>();
        map.put("total", total);
        map.put("success", success);
        map.put("failed", failed);
        map.put("unrecognized", unrecognized);
        return AjaxResult.success(map);
    }

    @Operation(summary = "更新识别记录")
    @PutMapping("/record")
    @Transactional
    public AjaxResult updateRecord(@RequestBody FoodRecognition record) {
        Long userId = SecurityUtils.getUserId();

        boolean success = aiImageService.lambdaUpdate()
                .eq(FoodRecognition::getId, record.getId())
                .eq(FoodRecognition::getUserId, userId)
                .set(record.getFoodName() != null, FoodRecognition::getFoodName, record.getFoodName())
                .set(record.getCalories() != null, FoodRecognition::getCalories, record.getCalories())
                .set(record.getStatus() != null, FoodRecognition::getStatus, record.getStatus())
                .update();

        if (!success) {
            return AjaxResult.error("记录不存在或更新失败");
        }

        return AjaxResult.success();
    }

    @Operation(summary = "删除识别记录")
    @DeleteMapping("/record/{id}")
    @Transactional
    public AjaxResult deleteRecord(@PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();

        boolean success = aiImageService.lambdaUpdate()
                .eq(FoodRecognition::getId, id)
                .eq(FoodRecognition::getUserId, userId)
                .remove();

        if (!success) {
            return AjaxResult.error("记录不存在或删除失败");
        }

        return AjaxResult.success();
    }

    private FoodRecognitionVO buildVO(FoodRecognition record) {
        return FoodRecognitionVO.builder()
                .id(record.getId())
                .foodName(record.getFoodName())
                .calories(record.getCalories())
                .protein(record.getProtein())
                .fat(record.getFat())
                .carbs(record.getCarbs())
                .fiber(record.getFiber())
                .confidence(record.getConfidence())
                .healthTip(record.getHealthTip())
                .resultJson(record.getResultJson())
                .status(record.getStatus())
                .errorMsg(record.getErrorMsg())
                .imageUrl(record.getImageUrl())
                .createTime(record.getCreateTime())
                .build();
    }

    private String extractJson(String content) {
        if (content == null) {
            return null;
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('\n');
            int end = trimmed.lastIndexOf("```");
            if (start != -1 && end > start) {
                trimmed = trimmed.substring(start + 1, end).trim();
            }
        }
        return trimmed;
    }
}
