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

    /** 食物名称 */
    private String foodName;

    /** 热量（千卡） */
    private Integer calories;

    /** 完整JSON结果 */
    private String resultJson;

    /** 状态：0-识别中 1-成功 2-失败 */
    private Integer status;

    /** 错误信息 */
    private String errorMsg;

    /** 图片访问路径 */
    private String imageUrl;

    /** 创建时间 */
    private LocalDateTime createTime;
}