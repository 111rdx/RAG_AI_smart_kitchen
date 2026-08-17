package com.ruoyi.user_controller;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.common.utils.file.MimeTypeUtils;
import com.ruoyi.domain.entity.FoodRecognition;
import com.ruoyi.domain.vo.FoodRecognitionVO;
import com.ruoyi.service.IAiImageService;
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
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/aiImage")
@Tag(name = "AI图片识别")
public class AiImageController {

    private final ChatClient chatClient;
    private final IAiImageService aiImageService;

    public AiImageController(ChatClient.Builder chatClientBuilder, IAiImageService aiImageService) {
        this.chatClient = chatClientBuilder.build();
        this.aiImageService = aiImageService;
    }

    /**
     * 同步识别食物热量
     */
    @Operation(summary = "AI识别热量（同步）")
    @PostMapping("/recognize")
    @Transactional
    public AjaxResult recognizeImage(@RequestParam("file") MultipartFile file) {
        try {
            Long userId = SecurityUtils.getUserId();

            // 1. 保存图片到磁盘
            String imageUrl = null;
            try {
                imageUrl = FileUploadUtils.upload(RuoYiConfig.getProfile() + "/aiImage", file, MimeTypeUtils.IMAGE_EXTENSION);
            } catch (Exception e) {
                log.warn("图片保存失败，继续执行AI识别", e);
            }

            // 2. 图片转 Resource
            ByteArrayResource imageResource = new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            };

            // 2. 构建消息
            MediaType mediaType = MediaTypeFactory.getMediaType(imageResource)
                    .orElse(MediaType.IMAGE_JPEG);

            UserMessage userMessage = new UserMessage(
                    "请分析这张食物图片，并回答以下问题：\n" +
                            "1. 这是什么食物？\n" +
                            "2. 估计这份食物的热量是多少千卡？\n" +
                            "请以JSON格式返回，包含'name'和'calories'字段。",
                    List.of(new Media(mediaType, imageResource))
            );

            // 3. 调用 AI
            String content = chatClient.prompt()
                    .messages(userMessage)
                    .call()
                    .content();

            // 4. 解析 JSON（去除 AI 可能返回的 markdown 代码块标记）
            JSONObject json = JSON.parseObject(extractJson(content));
            String foodName = json.getString("name");
            Integer calories = json.getInteger("calories");

            // 5. 保存到数据库
            FoodRecognition record = new FoodRecognition();
            record.setUserId(userId);
            record.setImageName(file.getOriginalFilename());
            record.setImageUrl(imageUrl);
            record.setFoodName(foodName);
            record.setCalories(calories);
            record.setResultJson(content);
            record.setStatus(1);
            aiImageService.save(record);

            return AjaxResult.success(FoodRecognitionVO.builder()
                    .id(record.getId())
                    .foodName(foodName)
                    .calories(calories)
                    .resultJson(content)
                    .status(1)
                    .imageUrl(imageUrl)
                    .build());

        } catch (IOException e) {
            log.error("图片读取失败", e);
            return AjaxResult.error("图片读取失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("识别失败", e);
            return AjaxResult.error("识别失败: " + e.getMessage());
        }
    }

    /**
     * 流式识别食物热量
     */
    @Operation(summary = "AI识别热量（流式）")
    @Transactional
    @Anonymous
    @PostMapping(value = "/recognize-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<?> recognizeImageStream(@RequestParam("file") MultipartFile file) {
        try {
            Long userIdTemp;
            try {
                userIdTemp = SecurityUtils.getUserId();
            } catch (Exception e) {
                userIdTemp = -1L;
            }
            final Long userId = userIdTemp;

            // 1. 保存图片到磁盘
            String imageUrlTemp = null;
            try {
                imageUrlTemp = FileUploadUtils.upload(RuoYiConfig.getProfile() + "/aiImage", file, MimeTypeUtils.IMAGE_EXTENSION);
            } catch (Exception e) {
                log.warn("图片保存失败，继续执行AI识别", e);
            }
            final String imageUrl = imageUrlTemp;

            // 2. 图片转 Resource
            ByteArrayResource imageResource = new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            };

            // 2. 构建消息
            MediaType mediaType = MediaTypeFactory.getMediaType(imageResource)
                    .orElse(MediaType.IMAGE_JPEG);

            UserMessage userMessage = new UserMessage(
                    "请分析这张食物图片，并回答以下问题：\n" +
                            "1. 这是什么食物？\n" +
                            "2. 估计这份食物的热量是多少千卡？\n" +
                            "请以JSON格式返回，包含'name'和'calories'字段。",
                    List.of(new Media(mediaType, imageResource))
            );

            // 3. 流式调用
            StringBuilder fullContent = new StringBuilder();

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

                                        FoodRecognition record = new FoodRecognition();
                                        record.setUserId(userId);
                                        record.setImageName(file.getOriginalFilename());
                                        record.setImageUrl(imageUrl);
                                        record.setFoodName(foodName);
                                        record.setCalories(calories);
                                        record.setResultJson(fullContent.toString());
                                        record.setStatus(1);
                                        aiImageService.save(record);

                                        log.info("流式识别完成并保存，userId: {}, foodName: {}", userId, foodName);
                                    }
                                } catch (Exception e) {
                                    log.error("保存识别记录失败", e);
                                }
                            })
                            .doOnError(e -> {
                                log.error("流式识别失败", e);
                            }));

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

    /**
     * 查询识别记录
     */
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

        return AjaxResult.success(FoodRecognitionVO.builder()
                .id(record.getId())
                .foodName(record.getFoodName())
                .calories(record.getCalories())
                .resultJson(record.getResultJson())
                .status(record.getStatus())
                .errorMsg(record.getErrorMsg())
                .imageUrl(record.getImageUrl())
                .createTime(record.getCreateTime())
                .build());
    }

    /**
     * 查询识别历史
     */
    @Operation(summary = "查询识别历史")
    @GetMapping("/history")
    public AjaxResult getHistory() {
        Long userId = SecurityUtils.getUserId();
        List<FoodRecognitionVO> list = aiImageService.lambdaQuery()
                .eq(FoodRecognition::getUserId, userId)
                .orderByDesc(FoodRecognition::getCreateTime)
                .list()
                .stream()
                .map(record -> FoodRecognitionVO.builder()
                        .id(record.getId())
                        .foodName(record.getFoodName())
                        .calories(record.getCalories())
                        .status(record.getStatus())
                        .errorMsg(record.getErrorMsg())
                        .imageUrl(record.getImageUrl())
                        .createTime(record.getCreateTime())
                        .build())
                .toList();

        return AjaxResult.success(list);
    }

    /**
     * 更新识别记录（手动修正食物名称/热量）
     */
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

    /**
     * 删除识别记录
     */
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

    /**
     * 从 AI 返回内容中提取 JSON，去除 markdown 代码块标记（```json ... ```）
     */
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