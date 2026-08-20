package com.mashang.service.impl;

import com.mashang.domain.dto.MsUserLoginByCodeDto;
import com.mashang.domain.dto.MsUserLoginByPwdDto;
import com.mashang.domain.dto.MsUserRegisterDto;
import com.mashang.domain.dto.MsUserSendCodeDto;
import com.mashang.domain.entity.AppLoginUser;
import com.mashang.domain.entity.MsUser;
import com.mashang.mapper.MsUserMapper;
import com.mashang.service.MsUserAuthService;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.exception.ServiceException;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Random;
import java.util.concurrent.TimeUnit;

@Service
public class MsUserAuthServiceImpl implements MsUserAuthService {
    private static final String APP_SMS_CODE_KEY = "app:sms:code:";

    @Resource
    private MsUserMapper msUserMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public AppLoginUser loginByPassword(MsUserLoginByPwdDto dto) {
        SysUser user = msUserMapper.selectByPhone(dto.getPhone());

        if (user == null) {
            throw new ServiceException("手机号未注册");
        }

        if ("1".equals(user.getStatus())) {
            throw new ServiceException("账号已被禁用");
        }

        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new ServiceException("密码错误");
        }

        return buildAppLoginUser(user);
    }

    @Override
    public AppLoginUser loginByCode(MsUserLoginByCodeDto dto) {
        Object cacheCode = redisTemplate.opsForValue().get(APP_SMS_CODE_KEY + dto.getPhone());

        if (cacheCode == null || !cacheCode.toString().equals(dto.getCode())) {
            throw new ServiceException("验证码错误或已过期");
        }

        SysUser user = msUserMapper.selectByPhone(dto.getPhone());

        if (user == null) {
            throw new ServiceException("手机号未注册，请先注册");
        }

        if ("2".equals(user.getStatus())) {
            throw new ServiceException("账号已被禁用");
        }

        redisTemplate.delete(APP_SMS_CODE_KEY + dto.getPhone());

        return buildAppLoginUser(user);
    }

    @Override
    public AppLoginUser register(MsUserRegisterDto dto) {
        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new ServiceException("两次输入密码不一致");
        }

        Object cacheCode = redisTemplate.opsForValue().get(APP_SMS_CODE_KEY + dto.getPhone());

        if (cacheCode == null || !cacheCode.toString().equals(dto.getCode())) {
            throw new ServiceException("验证码错误或已过期");
        }

        SysUser existUser = msUserMapper.selectByPhone(dto.getPhone());

        if (existUser != null) {
            throw new ServiceException("该手机号已注册");
        }

        SysUser user = new SysUser();
        user.setPhonenumber(dto.getPhone());
        user.setNickName(dto.getNickName());
        user.setUserName(dto.getUserName());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setStatus("0");
        long milliTs = System.currentTimeMillis();
        user.setCreateTime(new Date(milliTs));
        user.setUpdateTime(new Date(milliTs));

        msUserMapper.insert(user);

        redisTemplate.delete(APP_SMS_CODE_KEY + dto.getPhone());

        return buildAppLoginUser(user);
    }

    @Override
    public void sendSmsCode(MsUserSendCodeDto dto) {
        String code = String.valueOf(100000 + new Random().nextInt(900000));

        // 防刷：判断redis是否还存在未过期验证码，60秒内不允许重复获取
//        Boolean hasKey = redisTemplate.hasKey(APP_SMS_CODE_KEY + dto.getPhone());
//        if(Boolean.TRUE.equals(hasKey)){
//            throw new com.ruoyi.common.exception.ServiceException("验证码尚未过期，请稍后再获取");
//        }

        redisTemplate.opsForValue().set(
                APP_SMS_CODE_KEY + dto.getPhone(),
                code,
                5,
                TimeUnit.MINUTES
        );

        System.out.println("手机号：" + dto.getPhone() + "，验证码：" + code);
    }

    private AppLoginUser buildAppLoginUser(SysUser user) {
        AppLoginUser loginUser = new AppLoginUser();
        loginUser.setUserId(user.getUserId());
        loginUser.setPhone(user.getPhonenumber());
        loginUser.setNickName(user.getNickName());
        loginUser.setPassword(user.getPassword());
        loginUser.setStatus(user.getStatus());
        return loginUser;
    }
}
