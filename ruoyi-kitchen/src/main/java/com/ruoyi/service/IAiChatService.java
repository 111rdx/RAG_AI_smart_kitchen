package com.ruoyi.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ruoyi.domain.entity.AiChatLog;
import reactor.core.publisher.Flux;

import java.util.Map;

public interface IAiChatService extends IService<AiChatLog> {

    Flux<String> chatStream(String message, Long currentUserId);

    Map<String, Object> getLogList(Integer pageNum, Integer pageSize, String keyword, Integer markStatus, Long userId);

    AiChatLog getLogDetail(Long logId);

    boolean markLog(Long logId, Integer markStatus, Long userId);

    Map<String, Object> getStatistics(Long userId);

    Map<String, Object> getLogDetailWithUserName(Long logId, Long userId);
}
