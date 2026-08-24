package com.mashang.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import java.util.Date;

@Data
public class MsPunish {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String punishType;
    private String punishDuration;
    private Long userId;
    private String punishReason;
    private Long operatorId;
    private Date punishStartTime;
    private Date punishEndTime;
    private Long status;
    private Date createTime;
    private Date updateTime;
}
