package com.ruoyi.task;

import com.ruoyi.config.SearchProperties;
import com.ruoyi.config.SearchRabbitConfig;
import com.ruoyi.domain.dto.SearchIndexMessage;
import com.ruoyi.domain.entity.SearchIndexOutbox;
import com.ruoyi.mapper.SearchIndexOutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class SearchIndexOutboxPublisher
{
    private final SearchIndexOutboxMapper outboxMapper;
    private final RabbitTemplate rabbitTemplate;
    private final SearchProperties properties;

    @Scheduled(fixedDelayString = "${search.outbox.publish-delay:1000}")
    public void publishReadyMessages()
    {
        List<SearchIndexOutbox> messages = outboxMapper.selectReady(LocalDateTime.now(),
                properties.getOutbox().getBatchSize());
        for (SearchIndexOutbox outbox : messages)
        {
            publish(outbox);
        }
    }

    private void publish(SearchIndexOutbox outbox)
    {
        String messageId = outbox.getAggregateType() + ':' + outbox.getAggregateId() + ':' + outbox.getEventVersion();
        LocalDateTime occurredAt = outbox.getUpdateTime() == null ? LocalDateTime.now() : outbox.getUpdateTime();
        SearchIndexMessage payload = new SearchIndexMessage(messageId, outbox.getAggregateType(),
                outbox.getAggregateId(), outbox.getEventVersion(), occurredAt,
                SearchIndexMessage.CURRENT_SCHEMA_VERSION);
        CorrelationData correlation = new CorrelationData(messageId);
        try
        {
            rabbitTemplate.convertAndSend(SearchRabbitConfig.EXCHANGE, SearchRabbitConfig.ROUTING_KEY, payload,
                    message -> {
                        message.getMessageProperties().setMessageId(messageId);
                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        message.getMessageProperties().setHeader("x-search-retry-count", 0);
                        return message;
                    }, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture().get(
                    properties.getOutbox().getConfirmTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (confirm.isAck() && correlation.getReturned() == null)
            {
                outboxMapper.deleteConfirmed(outbox.getAggregateType(), outbox.getAggregateId(),
                        outbox.getEventVersion());
                return;
            }
            markFailure(outbox, confirm.getReason() == null ? "RabbitMQ未确认或消息无法路由" : confirm.getReason());
        }
        catch (Exception e)
        {
            markFailure(outbox, summarize(e));
            log.warn("搜索索引Outbox消息发布失败，messageId={}", messageId, e);
        }
    }

    private void markFailure(SearchIndexOutbox outbox, String error)
    {
        int attempts = outbox.getAttemptCount() == null ? 0 : outbox.getAttemptCount();
        long delaySeconds = Math.min(300L, 1L << Math.min(attempts, 8));
        outboxMapper.markFailure(outbox.getAggregateType(), outbox.getAggregateId(), outbox.getEventVersion(),
                LocalDateTime.now().plusSeconds(delaySeconds), truncate(error));
    }

    private String summarize(Throwable throwable)
    {
        Throwable cause = throwable.getCause() == null ? throwable : throwable.getCause();
        return truncate(cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
    }

    private String truncate(String value)
    {
        if (value == null)
        {
            return "未知错误";
        }
        return value.length() > 500 ? value.substring(0, 500) : value;
    }
}
