package com.mashang.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import java.util.Date;

@Data
public class MsSign {

    @TableId(type = IdType.AUTO)
    private Long signId;

    private Long userId;

    private Long feedId;

    private Date signDate;

    private Date signTime;

    private String signText;

    private Long continuousDays;

    private String createBy;

    private Date createTime;

    private String updateBy;

    private Date updateTime;

    private String delFlag;
}
