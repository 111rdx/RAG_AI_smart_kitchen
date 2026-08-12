package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CreateGroupRequest
{
    @NotBlank(message = "群名称不能为空")
    @Size(max = 50, message = "群名称不能超过50个字符")
    private String name;
    @Size(max = 500, message = "群头像地址不能超过500个字符")
    private String avatar;
    @NotEmpty(message = "请至少邀请一位群成员")
    @Size(max = 499, message = "单次最多邀请499位成员")
    private List<Long> memberIds;
}
