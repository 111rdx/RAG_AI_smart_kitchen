package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NotificationPreferenceResponse
{
    private Boolean pushEnabled;
    private Boolean messageEnabled;
    private Boolean likeEnabled;
    private Boolean commentEnabled;
}
