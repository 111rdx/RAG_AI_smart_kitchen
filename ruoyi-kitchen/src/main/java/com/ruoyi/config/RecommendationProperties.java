package com.ruoyi.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 个性化推荐的可调参数。 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "recommendation")
public class RecommendationProperties
{
    private int retentionDays = 90;
    private int behaviorDecayDays = 30;
    private int freshnessDecayDays = 14;
    private int maxPageSize = 50;
    private int maxConsecutiveSameFeature = 2;
    private double exposureWeight = 0.2D;
    private double clickWeight = 1D;
    private double viewWeight = 2D;
    private double searchWeight = 3D;
    private double likeWeight = 4D;
    private double favoriteWeight = 6D;
    private double personalizationRatio = 0.60D;
    private double popularityRatio = 0.25D;
    private double freshnessRatio = 0.15D;
}
