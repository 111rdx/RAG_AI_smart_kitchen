package com.ruoyi.enums.common;

public interface CodeValue
{
    String getValue();

    // 等值判断
    default boolean matches(String databaseValue)
    {
        return getValue().equals(databaseValue);
    }

    // 合法性判断
    static <E extends Enum<E> & CodeValue> boolean contains(Class<E> enumClass, String value)
    {
        for (E item : enumClass.getEnumConstants())
        {
            if (item.matches(value))
            {
                return true;
            }
        }
        return false;
    }

}
