package com.mashang.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.mashang.domain.entity.AppLoginUser;
import com.mashang.service.AppTokenService;
import com.mashang.service.utils.AppJwtUtil;
import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.redis.RedisCache;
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
    @Resource
    private RedisCache redisCache;

    @Value("${token.expireTime}")
    private int expireTime;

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

    /**
     * 保存app登录用户到redis
     */
    public void setLoginUser(AppLoginUser loginUser, String token)
    {
        String redisKey = "app:login:token:" + token;
        // token过期时间，和jwt过期保持一致
        redisCache.setCacheObject(redisKey, loginUser, expireTime, TimeUnit.MINUTES);
    }

    @Override
    public AppLoginUser getLoginUser(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        String redisKey = "app:login:token:" + token;
        Object obj = redisCache.getCacheObject(redisKey);
        if(obj == null){
            return null;
        }
        // fastjson2方案：先转JSONObject，再转成目标实体
        JSONObject jsonObject = (JSONObject) obj;
        return JSON.to(AppLoginUser.class, jsonObject);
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
