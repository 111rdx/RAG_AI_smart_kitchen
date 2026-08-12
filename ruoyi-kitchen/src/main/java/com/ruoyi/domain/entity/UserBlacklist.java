package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_user_blacklist")
public class UserBlacklist
{
    private Long userId;
    private Long blockedUserId;
    private LocalDateTime createTime;
}
