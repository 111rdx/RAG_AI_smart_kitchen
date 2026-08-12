package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConversationMemberResponse
{
    private Long userId;
    private String nickName;
    private String avatar;
    private String memberRole;
}
