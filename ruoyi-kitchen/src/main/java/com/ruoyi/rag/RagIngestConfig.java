package com.ruoyi.rag;

import org.springframework.amqp.core.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;

@Configuration
@ConditionalOnProperty(prefix = "rag.ingest", name = "enabled", havingValue = "true")
public class RagIngestConfig {
    @Bean public org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler ragIngestScheduler() {
        var scheduler = new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("rag-jobs-");
        return scheduler;
    }
    public static final String EXCHANGE = "kitchen.rag.ingest.exchange";
    public static final String QUEUE = "kitchen.rag.ingest.queue";
    public static final String KEY = "ingest";
    @Bean public Declarables ragIngestTopology() {
        DirectExchange exchange = new DirectExchange(EXCHANGE, true, false);
        Queue queue = QueueBuilder.durable(QUEUE).quorum().build();
        return new Declarables(exchange, queue, BindingBuilder.bind(queue).to(exchange).with(KEY));
    }
}
