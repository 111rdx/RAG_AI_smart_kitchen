package com.ruoyi.rag;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** 显式完整 URL；HTTP 状态失败时不把密钥或上游响应正文暴露给用户。 */
public final class RagHttp {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private RagHttp() { }
    public static JsonNode post(ObjectMapper mapper, String url, String key, int seconds, Object payload) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(seconds))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)));
            if (key != null && !key.isBlank()) request.header("Authorization", "Bearer " + key);
            HttpResponse<String> response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) throw new IllegalStateException("模型 HTTP 状态 " + response.statusCode());
            return mapper.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); throw new IllegalStateException("模型请求被中断", e);
        } catch (java.io.IOException e) { throw new IllegalStateException("模型服务请求失败", e); }
    }
}
