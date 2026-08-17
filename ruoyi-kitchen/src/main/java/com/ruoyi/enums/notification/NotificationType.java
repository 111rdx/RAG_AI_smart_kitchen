package com.ruoyi.enums.notification;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 站内通知类型及其用户偏好分类。 */
@Getter
public enum NotificationType implements CodeValue
{
    RECIPE_AUDIT("RECIPE_AUDIT", Category.SYSTEM),
    FEED_AUDIT("FEED_AUDIT", Category.SYSTEM),
    RECIPE_LIKE("RECIPE_LIKE", Category.LIKE),
    FEED_LIKE("FEED_LIKE", Category.LIKE),
    RECIPE_COMMENT("RECIPE_COMMENT", Category.COMMENT),
    FEED_COMMENT("FEED_COMMENT", Category.COMMENT),
    RECIPE_COMMENT_LIKE("RECIPE_COMMENT_LIKE", Category.LIKE),
    FEED_COMMENT_LIKE("FEED_COMMENT_LIKE", Category.LIKE),
    USER_FOLLOW("USER_FOLLOW", Category.SYSTEM),
    GROUP_INVITE("GROUP_INVITE", Category.MESSAGE),
    GROUP_REMOVED("GROUP_REMOVED", Category.MESSAGE),
    GROUP_DISBANDED("GROUP_DISBANDED", Category.MESSAGE),
    GROUP_ANNOUNCEMENT("GROUP_ANNOUNCEMENT", Category.MESSAGE);

    private final String value;
    private final Category category;

    NotificationType(String value, Category category)
    {
        this.value = value;
        this.category = category;
    }

    public static Category categoryOf(String value)
    {
        for (NotificationType item : values())
        {
            if (item.matches(value)) return item.category;
        }
        return Category.SYSTEM;
    }

    public enum Category
    {
        SYSTEM,
        MESSAGE,
        LIKE,
        COMMENT
    }
}
