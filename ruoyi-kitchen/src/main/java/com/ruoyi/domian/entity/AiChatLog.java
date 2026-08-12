package com.ruoyi.domian.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AiChatLog {

    @ApiModelProperty("记录id")
    @TableId(type = IdType.AUTO)
    private Long logId;

    @ApiModelProperty("用户id")
    private Long userId;

    @ApiModelProperty("用户提问")
    private String userMessage;

    @ApiModelProperty("AI完整回答(存库)")
    private String aiResponse;

    @ApiModelProperty("创建时间")
    private Date createTime;
}
