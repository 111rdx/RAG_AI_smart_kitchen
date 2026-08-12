package com.ruoyi.enums.banner;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 轮播图状态。 */
@Getter
public enum BannerStatus implements CodeValue
{
    ONLINE("0"),
    OFFLINE("1");

    private final String value;

    BannerStatus(String value)
    {
        this.value = value;
    }
}
