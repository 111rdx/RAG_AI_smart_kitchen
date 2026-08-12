package com.ruoyi.enums.banner;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 首页轮播图跳转类型。 */
@Getter
public enum BannerLinkType implements CodeValue
{
    RECIPE("0"),
    CATEGORY("1"),
    TOPIC("2"),
    URL("3");

    private final String value;

    BannerLinkType(String value)
    {
        this.value = value;
    }
}
