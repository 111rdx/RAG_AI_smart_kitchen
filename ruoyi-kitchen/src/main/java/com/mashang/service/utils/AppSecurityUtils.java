package com.mashang.service.utils;

import com.mashang.domain.entity.AppLoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;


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
