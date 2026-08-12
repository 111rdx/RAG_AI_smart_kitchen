package com.mashang.controller;

import com.mashang.service.IMsSignService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;
import com.ruoyi.common.core.controller.BaseController;

@RestController
@RequestMapping("/msSign")
@Tag(name = "打卡模块")
public class MsSignController extends BaseController {

    @Autowired
    private IMsSignService msSignService;

}
