package com.ruoyi.service;

import reactor.core.publisher.Flux;

public interface IAiChatService {

    Flux<String> chatStream(String message, Long currentUserId);
}
