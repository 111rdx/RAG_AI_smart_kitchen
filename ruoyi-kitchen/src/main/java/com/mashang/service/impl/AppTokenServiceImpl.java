package com.mashang.service.impl;

import com.mashang.domain.entity.AppLoginUser;
import com.mashang.service.AppTokenService;
import com.mashang.service.utils.AppJwtUtil;
import com.mashang.service.utils.AppSecurityUtils;
import io.jsonwebtoken.Claims;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class AppTokenServiceImpl implements AppTokenService {
    private static final String APP_LOGIN_TOKEN_KEY = "app:login:token:";

    @Value("${token.expireTime}")
    private long expireTime;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private AppJwtUtil appJwtUtil;

    @Override
    public String createToken(AppLoginUser appLoginUser) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("app_user_id", appLoginUser.getUserId());
        claims.put("phone", appLoginUser.getPhone());

        String token = appJwtUtil.createToken(claims);

        redisTemplate.opsForValue().set(
                APP_LOGIN_TOKEN_KEY + token,
                appLoginUser,
                expireTime,
                TimeUnit.MINUTES
        );

        return token;
    }

    @Override
    public AppLoginUser getLoginUser(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        Claims claims = appJwtUtil.parseToken(token);
        if (claims == null) {
            return null;
        }

        Object obj = redisTemplate.opsForValue().get(APP_LOGIN_TOKEN_KEY + token);

        if (obj instanceof AppLoginUser) {
            return (AppLoginUser) obj;
        }

        return null;
    }

    @Override
    public void deleteToken(String token) {
        redisTemplate.delete(APP_LOGIN_TOKEN_KEY + token);
    }

    @Override
    public void refreshToken(String token) {
        String redisKey = APP_LOGIN_TOKEN_KEY + token;

        if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
            redisTemplate.expire(redisKey, expireTime, TimeUnit.MINUTES);
        }
    }
}
