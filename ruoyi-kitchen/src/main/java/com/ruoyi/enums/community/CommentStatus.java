package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 评论状态。 */
@Getter
public enum CommentStatus implements CodeValue
{
    NORMAL("0"),
    HIDDEN("1");

    private final String value;

    CommentStatus(String value)
    {
        this.value = value;
    }
}
