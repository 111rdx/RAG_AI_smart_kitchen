package com.mashang.service.utils;

import com.mashang.domain.entity.AppLoginUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Component
public class AppSecurityUtils {
    public static AppLoginUser getAppLoginUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null) {
            return null;
        }

        Object principal = authentication.getPrincipal();

        if (principal instanceof AppLoginUser) {
            return (AppLoginUser) principal;
        }

        return null;
    }

    public static Long getAppUserId() {
        AppLoginUser loginUser = getAppLoginUser();
        return loginUser != null ? loginUser.getUserId() : null;
    }

    public static String getAppPhone() {
        AppLoginUser loginUser = getAppLoginUser();
        return loginUser != null ? loginUser.getPhone() : null;
    }
}
