package com.mashang.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import java.util.Date;

@Data
public class MsContentInteraction {

    @TableId(type = IdType.AUTO)
    private Long interactionId;
    private Long userId;
    private String targetType;
    private Long targetId;
    private String actionType;
    private Date createTime;
}
