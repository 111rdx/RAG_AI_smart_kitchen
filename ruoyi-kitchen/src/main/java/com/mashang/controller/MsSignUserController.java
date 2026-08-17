package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mashang.domain.create.MsSignCreate;
import com.mashang.domain.entity.MsSign;
import com.mashang.domain.vo.MsSignVo;
import com.mashang.mapping.MsSignMapping;
import com.mashang.service.IMsSignService;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageQuery;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Date;

@RestController
@RequestMapping("/msSignUser")
@Tag(name = "用户端打卡模块")
public class MsSignUserController extends BaseController {

    @Autowired
    private IMsSignService msSignService;


    @Operation(summary = "打卡首页(用户端)", description = "首页展示打卡参数")
    @GetMapping("/userList")
    public TableDataInfo<MsSignVo> userList(PageQuery pageQuery) {
        //首页参数
        LambdaQueryWrapper<MsSign> lqw = new LambdaQueryWrapper<>();
        //根据创建时间倒序排列（Desc倒序，Asc正序）
        lqw.orderByDesc(MsSign::getCreateTime);
        return null;
    }

    @Operation(summary = "新增打卡",description = "打卡签到")
    @PostMapping("/create")
    public R<MsSignCreate> create(@RequestBody @Validated MsSignCreate msSignCreate) {
        MsSign create = MsSignMapping.INSTANCE.toCreate(msSignCreate);
        //获取创建人
        create.setCreateBy(SecurityUtils.getUsername());
        create.setUpdateBy(SecurityUtils.getUsername());
        //获取创建时间
        long milliTs = System.currentTimeMillis();
        create.setCreateTime(new Date(milliTs));
        create.setUpdateTime(new Date(milliTs));
        return msSignService.save(create) ? R.ok() : R.fail();
    }
}
