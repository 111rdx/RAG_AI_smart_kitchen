package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class BlacklistUserResponse
{
    private Long userId;
    private String nickName;
    private String avatar;
    private LocalDateTime blockedTime;
}
