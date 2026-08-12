package com.ruoyi.config;

import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.framework.web.service.TokenService;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class MessageWebSocketConfig implements WebSocketMessageBrokerConfigurer
{
    private final TokenService tokenService;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry)
    {
        registry.enableSimpleBroker("/queue");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry)
    {
        registry.addEndpoint("/ws/messages").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration)
    {
        registration.interceptors(new ChannelInterceptor()
        {
            @Override
            public Message<?> preSend(@NotNull Message<?> message, @NotNull MessageChannel channel)
            {
                StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
                if (StompCommand.CONNECT.equals(accessor.getCommand()))
                {
                    String authorization = accessor.getFirstNativeHeader(Constants.TOKEN);
                    if (StringUtils.isBlank(authorization)) authorization = accessor.getFirstNativeHeader("Authorization");
                    if (authorization != null && authorization.startsWith(Constants.TOKEN_PREFIX))
                        authorization = authorization.substring(Constants.TOKEN_PREFIX.length());
                    LoginUser loginUser = tokenService.getLoginUser(authorization);
                    if (loginUser == null) throw new IllegalArgumentException("WebSocket 登录已失效");
                    tokenService.verifyToken(loginUser);
                    accessor.setUser(() -> String.valueOf(loginUser.getUserId()));
                }
                return message;
            }
        });
    }
}
