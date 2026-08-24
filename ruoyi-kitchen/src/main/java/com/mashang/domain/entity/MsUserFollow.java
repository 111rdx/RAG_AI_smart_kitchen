package com.mashang.domain.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;
import java.util.Date;

@Data
public class MsUserFollow {

    @TableId(type = IdType.AUTO)
    private Long followerId;
    private Long followedId;
    private Date createTime;
}
