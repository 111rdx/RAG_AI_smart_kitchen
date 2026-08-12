package com.mashang.controller;

import com.mashang.service.IMsUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;
import com.ruoyi.common.core.controller.BaseController;

@RestController
@RequestMapping("/msUser")
@Tag(name = "登录注册模块")
public class MsUserController extends BaseController {

    @Autowired
    private IMsUserService msUserService;

}
