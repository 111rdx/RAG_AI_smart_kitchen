package com.ruoyi.task;

import com.ruoyi.service.IRecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 定期清理过期搜索及推荐行为。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendationBehaviorCleanupTask
{
    private final IRecommendationService recommendationService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void clearExpiredBehaviors()
    {
        int deleted = recommendationService.clearExpiredBehaviors();
        log.info("清理过期推荐行为完成，删除 {} 条", deleted);
    }
}
