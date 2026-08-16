package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("food_recognition")
public class FoodRecognition {

    @TableId(type = IdType.AUTO)
    private Long id;

    @ApiModelProperty("用户ID")
    private Long userId;

    @ApiModelProperty("图片名称")
    private String imageName;

    @ApiModelProperty("图片路径/URL")
    private String imageUrl;

    @ApiModelProperty("识别结果 - 食物名称")
    private String foodName;

    @ApiModelProperty("识别结果 - 热量（千卡）")
    private Integer calories;

    @ApiModelProperty("蛋白质（克）")
    private Double protein;

    @ApiModelProperty("脂肪（克）")
    private Double fat;

    @ApiModelProperty("碳水化合物（克）")
    private Double carbs;

    @ApiModelProperty("膳食纤维（克）")
    private Double fiber;

    @ApiModelProperty("识别置信度（0-100）")
    private Double confidence;

    @ApiModelProperty("健康提示")
    private String healthTip;

    @ApiModelProperty("识别结果 - 完整JSON")
    private String resultJson;

    @ApiModelProperty("别状态：0-识别中 1-成功 2-失败 ")
    private Integer status;

    @ApiModelProperty("错误信息")
    private String errorMsg;

    @ApiModelProperty("创建时间")
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @ApiModelProperty("更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;
}
