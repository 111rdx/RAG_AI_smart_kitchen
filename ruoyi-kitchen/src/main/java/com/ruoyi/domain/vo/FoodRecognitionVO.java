package com.ruoyi.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FoodRecognitionVO {

    private Long id;

    private String foodName;

    private Integer calories;

    private Double protein;

    private Double fat;

    private Double carbs;

    private Double fiber;

    private Double confidence;

    private String healthTip;

    private String resultJson;

    private Integer status;

    private String errorMsg;

    private String imageUrl;

    private LocalDateTime createTime;
}
