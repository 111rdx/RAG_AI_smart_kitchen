package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

/** 热门话题及参与动态数。 */
@Getter
@Setter
public class FeedTopicResponse
{
    private String topic;
    private Long feedCount;
}
