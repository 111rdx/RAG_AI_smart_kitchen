package com.ruoyi.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/** 个性化推荐的可调参数。 */
@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "recommendation")
public class RecommendationProperties
{
    @Min(1)
    private int retentionDays = 90;
    @Min(1)
    private int behaviorDecayDays = 30;
    @Min(1)
    private int freshnessDecayDays = 14;
    @Min(1)
    @Max(200)
    private int maxPageSize = 50;
    @Min(1)
    @Max(20)
    private int maxConsecutiveSameFeature = 2;
    @Min(100)
    @Max(2000)
    private int candidatePoolSize = 500;
    @Min(1)
    @Max(1440)
    private int sessionTtlMinutes = 15;
    @Min(0)
    @Max(90)
    private int exposureExclusionDays = 7;
    @DecimalMin("0.0")
    private double exposureWeight = 0.2D;
    @DecimalMin("0.0")
    private double clickWeight = 1D;
    @DecimalMin("0.0")
    private double viewWeight = 2D;
    @DecimalMin("0.0")
    private double searchWeight = 3D;
    @DecimalMin("0.0")
    private double likeWeight = 4D;
    @DecimalMin("0.0")
    private double favoriteWeight = 6D;
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double personalizationRatio = 0.60D;
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double popularityRatio = 0.25D;
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double freshnessRatio = 0.15D;

    @AssertTrue(message = "推荐排序权重之和必须等于1")
    public boolean isRankingRatioValid()
    {
        return Math.abs(personalizationRatio + popularityRatio + freshnessRatio - 1D) < 0.000001D;
    }
}
