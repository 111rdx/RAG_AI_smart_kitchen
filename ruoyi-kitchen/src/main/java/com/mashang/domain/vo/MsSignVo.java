package com.mashang.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
public class MsSignVo {
    @Schema(description = "打卡日期")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private Date signDate;

    @Schema(description = "打卡时间")
    @JsonFormat(pattern = "HH:mm:ss", timezone = "GMT+8")
    private Date signTime;

    @Schema(description = "打卡备注")
    private String signText;

    @Schema(description = "连续打卡次数")
    private Long continuousDays;


    @Schema(description = "菜谱标题")
    private String title;

    @Schema(description = "菜谱图片")
    private String coverUrl;
}
