package com.ruoyi.enums.message;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 会话成员状态。 */
@Getter
public enum ConversationMemberStatus implements CodeValue
{
    NORMAL("0"),
    EXITED_OR_REMOVED("1");

    private final String value;

    ConversationMemberStatus(String value)
    {
        this.value = value;
    }
}
