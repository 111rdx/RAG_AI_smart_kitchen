package com.ruoyi.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@EnableRabbit
@Configuration
public class SearchRabbitConfig
{
    public static final String EXCHANGE = "kitchen.search.index.exchange";
    public static final String ROUTING_KEY = "recipe.changed";
    public static final String QUEUE = "kitchen.search.index.queue";
    public static final String RETRY_EXCHANGE = "kitchen.search.index.retry.exchange";
    public static final String RETRY_10S_QUEUE = "kitchen.search.index.retry.10s.queue";
    public static final String RETRY_1M_QUEUE = "kitchen.search.index.retry.1m.queue";
    public static final String RETRY_10M_QUEUE = "kitchen.search.index.retry.10m.queue";
    public static final String RETRY_10S_KEY = "retry.10s";
    public static final String RETRY_1M_KEY = "retry.1m";
    public static final String RETRY_10M_KEY = "retry.10m";
    public static final String DEAD_EXCHANGE = "kitchen.search.index.dlx";
    public static final String DEAD_QUEUE = "kitchen.search.index.dead.queue";
    public static final String DEAD_KEY = "dead";

    @Bean
    public DirectExchange searchIndexExchange()
    {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue searchIndexQueue()
    {
        return QueueBuilder.durable(QUEUE)
                .quorum()
                .deadLetterExchange(DEAD_EXCHANGE)
                .deadLetterRoutingKey(DEAD_KEY)
                .build();
    }

    @Bean
    public Binding searchIndexBinding(Queue searchIndexQueue, DirectExchange searchIndexExchange)
    {
        return BindingBuilder.bind(searchIndexQueue).to(searchIndexExchange).with(ROUTING_KEY);
    }

    @Bean
    public DirectExchange searchRetryExchange()
    {
        return new DirectExchange(RETRY_EXCHANGE, true, false);
    }

    @Bean
    public Queue searchRetry10sQueue()
    {
        return retryQueue(RETRY_10S_QUEUE, 10_000);
    }

    @Bean
    public Queue searchRetry1mQueue()
    {
        return retryQueue(RETRY_1M_QUEUE, 60_000);
    }

    @Bean
    public Queue searchRetry10mQueue()
    {
        return retryQueue(RETRY_10M_QUEUE, 600_000);
    }

    @Bean
    public Binding searchRetry10sBinding(Queue searchRetry10sQueue, DirectExchange searchRetryExchange)
    {
        return BindingBuilder.bind(searchRetry10sQueue).to(searchRetryExchange).with(RETRY_10S_KEY);
    }

    @Bean
    public Binding searchRetry1mBinding(Queue searchRetry1mQueue, DirectExchange searchRetryExchange)
    {
        return BindingBuilder.bind(searchRetry1mQueue).to(searchRetryExchange).with(RETRY_1M_KEY);
    }

    @Bean
    public Binding searchRetry10mBinding(Queue searchRetry10mQueue, DirectExchange searchRetryExchange)
    {
        return BindingBuilder.bind(searchRetry10mQueue).to(searchRetryExchange).with(RETRY_10M_KEY);
    }

    @Bean
    public DirectExchange searchDeadExchange()
    {
        return new DirectExchange(DEAD_EXCHANGE, true, false);
    }

    @Bean
    public Queue searchDeadQueue()
    {
        return QueueBuilder.durable(DEAD_QUEUE).quorum().build();
    }

    @Bean
    public Binding searchDeadBinding(Queue searchDeadQueue, DirectExchange searchDeadExchange)
    {
        return BindingBuilder.bind(searchDeadQueue).to(searchDeadExchange).with(DEAD_KEY);
    }

    @Bean
    public MessageConverter searchMessageConverter()
    {
        return new Jackson2JsonMessageConverter();
    }

    private Queue retryQueue(String name, int ttl)
    {
        return QueueBuilder.durable(name)
                .quorum()
                .ttl(ttl)
                .deadLetterExchange(EXCHANGE)
                .deadLetterRoutingKey(ROUTING_KEY)
                .build();
    }
}
