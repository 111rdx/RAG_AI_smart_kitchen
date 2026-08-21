package com.ruoyi.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

@Configuration
@ConditionalOnProperty(prefix = "search.elasticsearch", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SearchElasticsearchConfig
{
    @Bean(destroyMethod = "close")
    public RestClient searchRestClient(SearchProperties properties)
    {
        SearchProperties.Elasticsearch config = properties.getElasticsearch();
        HttpHost[] hosts = Arrays.stream(config.getUris()).map(HttpHost::create).toArray(HttpHost[]::new);
        RestClientBuilder builder = RestClient.builder(hosts)
                .setRequestConfigCallback(request -> request
                        .setConnectTimeout((int) config.getConnectTimeout().toMillis())
                        .setSocketTimeout((int) config.getSocketTimeout().toMillis()));
        if (config.getUsername() != null && !config.getUsername().isBlank())
        {
            BasicCredentialsProvider credentials = new BasicCredentialsProvider();
            credentials.setCredentials(AuthScope.ANY,
                    new UsernamePasswordCredentials(config.getUsername(), config.getPassword()));
            builder.setHttpClientConfigCallback(client -> client.setDefaultCredentialsProvider(credentials));
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    public RestClientTransport searchTransport(RestClient searchRestClient)
    {
        return new RestClientTransport(searchRestClient, new JacksonJsonpMapper());
    }

    @Bean
    public ElasticsearchClient searchElasticsearchClient(RestClientTransport searchTransport)
    {
        return new ElasticsearchClient(searchTransport);
    }
}
