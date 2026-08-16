package com.ruoyi.domain.entity;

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

    @ApiModelProperty("模型类型：chat-聊天模型 vision-识图模型")
    private String modelType;

    @ApiModelProperty("使用的模型名称")
    private String modelName;

    @ApiModelProperty("Token消耗")
    private Integer tokenConsumed;

    @ApiModelProperty("标记状态：0-正常 1-警告 2-违规")
    private Integer markStatus;

    @ApiModelProperty("创建时间")
    private Date createTime;
}
