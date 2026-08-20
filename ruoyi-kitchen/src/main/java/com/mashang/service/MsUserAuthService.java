package com.mashang.service;

import com.mashang.domain.dto.MsUserLoginByCodeDto;
import com.mashang.domain.dto.MsUserLoginByPwdDto;
import com.mashang.domain.dto.MsUserRegisterDto;
import com.mashang.domain.dto.MsUserSendCodeDto;
import com.mashang.domain.entity.AppLoginUser;

public interface MsUserAuthService {
    AppLoginUser loginByPassword(MsUserLoginByPwdDto dto);

    AppLoginUser loginByCode(MsUserLoginByCodeDto dto);

    AppLoginUser register(MsUserRegisterDto dto);

    void sendSmsCode(MsUserSendCodeDto dto);
}
