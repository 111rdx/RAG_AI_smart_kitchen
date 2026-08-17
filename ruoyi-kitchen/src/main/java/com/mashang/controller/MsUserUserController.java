package com.mashang.controller;

import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.MsUserUserVo;
import com.mashang.mapping.MsUserMapping;
import com.mashang.service.IMsUserService;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/msUserUser")
@Tag(name = "用户端登录注册模块")
public class MsUserUserController extends BaseController {

    @Autowired
    private IMsUserService msUserService;

    @Operation(summary = "用户首页(用户端)", description = "首页展示用户参数")
    @GetMapping("/userList")
    public R<MsUserUserVo> userDetails(@RequestParam @Validated Long userId) {
        MsUser user = msUserService.getById(userId);
        MsUserUserVo vo = MsUserMapping.INSTANCE.toUserVo(user);
        return R.ok(vo);
    }
}
