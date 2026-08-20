package com.ruoyi.task;

import com.rabbitmq.client.Channel;
import com.ruoyi.config.SearchProperties;
import com.ruoyi.config.SearchRabbitConfig;
import com.ruoyi.domain.dto.SearchIndexMessage;
import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.service.IRecipeSearchEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class SearchIndexMessageConsumer
{
    private static final String RETRY_HEADER = "x-search-retry-count";

    private final IRecipeSearchEngine searchEngine;
    private final RabbitTemplate rabbitTemplate;
    private final SearchProperties properties;

    @RabbitListener(queues = SearchRabbitConfig.QUEUE)
    public void consume(SearchIndexMessage payload, Message message, Channel channel) throws Exception
    {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try
        {
            validate(payload);
            searchEngine.synchronize(SearchAggregateType.valueOf(payload.getAggregateType()), payload.getAggregateId());
            channel.basicAck(deliveryTag, false);
        }
        catch (Exception e)
        {
            int retryCount = retryCount(message);
            log.warn("搜索索引消息消费失败，messageId={}，retryCount={}",
                    payload == null ? null : payload.getMessageId(), retryCount, e);
            try
            {
                if (payload == null)
                {
                    channel.basicNack(deliveryTag, false, false);
                    return;
                }
                if (retryCount >= properties.getRabbit().getMaxRetries() - 1)
                {
                    republish(SearchRabbitConfig.DEAD_EXCHANGE, SearchRabbitConfig.DEAD_KEY, payload,
                            retryCount + 1, e);
                }
                else
                {
                    republish(SearchRabbitConfig.RETRY_EXCHANGE, retryRoutingKey(retryCount + 1), payload,
                            retryCount + 1, e);
                }
                channel.basicAck(deliveryTag, false);
            }
            catch (Exception publishException)
            {
                log.error("搜索索引失败消息重新发布失败，保留原消息重试", publishException);
                channel.basicNack(deliveryTag, false, true);
            }
        }
    }

    private void republish(String exchange, String routingKey, SearchIndexMessage payload, int retryCount,
            Exception failure)
            throws Exception
    {
        String correlationId = payload.getMessageId() + ":retry:" + retryCount;
        CorrelationData correlation = new CorrelationData(correlationId);
        rabbitTemplate.convertAndSend(exchange, routingKey, payload, amqpMessage -> {
            amqpMessage.getMessageProperties().setMessageId(payload.getMessageId());
            amqpMessage.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            amqpMessage.getMessageProperties().setHeader(RETRY_HEADER, retryCount);
            amqpMessage.getMessageProperties().setHeader("x-search-last-error", summarize(failure));
            return amqpMessage;
        }, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(
                properties.getOutbox().getConfirmTimeout().toMillis(), TimeUnit.MILLISECONDS);
        if (!confirm.isAck() || correlation.getReturned() != null)
        {
            throw new IllegalStateException(confirm.getReason() == null ? "RabbitMQ重试消息未确认" : confirm.getReason());
        }
    }

    private void validate(SearchIndexMessage payload)
    {
        if (payload == null || payload.getMessageId() == null || payload.getAggregateType() == null
                || payload.getAggregateId() == null || payload.getEventVersion() == null
                || !Integer.valueOf(SearchIndexMessage.CURRENT_SCHEMA_VERSION).equals(payload.getSchemaVersion()))
        {
            throw new IllegalArgumentException("搜索索引消息格式或版本不合法");
        }
        SearchAggregateType.valueOf(payload.getAggregateType());
    }

    private int retryCount(Message message)
    {
        Object value = message.getMessageProperties().getHeaders().get(RETRY_HEADER);
        return value instanceof Number number ? number.intValue() : 0;
    }

    private String retryRoutingKey(int retryCount)
    {
        if (retryCount == 1)
        {
            return SearchRabbitConfig.RETRY_10S_KEY;
        }
        if (retryCount == 2)
        {
            return SearchRabbitConfig.RETRY_1M_KEY;
        }
        return SearchRabbitConfig.RETRY_10M_KEY;
    }

    private String summarize(Throwable throwable)
    {
        String message = throwable.getMessage();
        if (message == null || message.isBlank())
        {
            message = throwable.getClass().getSimpleName();
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
