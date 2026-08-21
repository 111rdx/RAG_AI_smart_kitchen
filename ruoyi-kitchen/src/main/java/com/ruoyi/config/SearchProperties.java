package com.ruoyi.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Getter
@Setter
@Validated
@Component
@ConfigurationProperties(prefix = "search")
public class SearchProperties
{
    @Valid
    private Elasticsearch elasticsearch = new Elasticsearch();
    @Valid
    private Outbox outbox = new Outbox();
    @Valid
    private Rabbit rabbit = new Rabbit();

    @Getter
    @Setter
    public static class Elasticsearch
    {
        private boolean enabled = true;
        private String[] uris = {"http://localhost:9200"};
        private String username;
        private String password;
        private String indexAlias = "ms_recipe_search";
        private String indexVersion = "v1";
        private Duration connectTimeout = Duration.ofSeconds(2);
        private Duration socketTimeout = Duration.ofSeconds(3);
        @Min(1)
        @Max(2000)
        private int bulkSize = 500;
        @Min(1)
        @Max(100)
        private int maxPageSize = 50;
    }

    @Getter
    @Setter
    public static class Outbox
    {
        @Min(1)
        @Max(1000)
        private int batchSize = 200;
        @Min(100)
        private long publishDelay = 1000;
        private Duration confirmTimeout = Duration.ofSeconds(5);
    }

    @Getter
    @Setter
    public static class Rabbit
    {
        @Min(1)
        @Max(20)
        private int maxRetries = 5;
    }
}
