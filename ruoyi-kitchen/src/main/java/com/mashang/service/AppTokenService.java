package com.mashang.service;

import com.mashang.domain.entity.AppLoginUser;
import org.springframework.stereotype.Service;

@Service
public interface AppTokenService {
    String createToken(AppLoginUser appLoginUser);

    AppLoginUser getLoginUser(String token);

    void deleteToken(String token);

    void refreshToken(String token);

    void setLoginUser(AppLoginUser loginUser, String token);

}
