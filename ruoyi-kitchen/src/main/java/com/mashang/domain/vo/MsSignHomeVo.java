package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
public class MsSignHomeVo {
    /** 打卡记录列表 */
    private List<MsSignVo> records;

    /** 本月打卡天数 */
    @Schema(description = "本月打卡天数")
    private Integer monthSignDay;

    /** 连续打卡天数 */
    @Schema(description = "连续打卡天数")
    private Integer continueSignDay;
}
