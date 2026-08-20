package com.mashang.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MsUserRegisterDto {
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$",message = "手机号格式错误")
    private String phone;

    @NotBlank(message = "验证码不能为空")
    private String code;

    @NotBlank(message = "账号不能为空")
    @Size(max = 30,message = "账号长度不能超过30")
    private String userName;

    @NotBlank(message = "昵称不能为空")
    @Size(max = 30,message = "昵称长度不能超过30")
    private String nickName;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6,max = 20,message = "密码必须6‑20位")
    private String password;

    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;
}
