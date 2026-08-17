package com.mashang.controller;

import com.mashang.service.IMsUserService;
import com.ruoyi.common.core.controller.BaseController;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/msUser")
@Tag(name = "管理端登录注册模块")
public class MsUserController extends BaseController {

    @Autowired
    private IMsUserService msUserService;

}
