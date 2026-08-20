package com.mashang.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.create.MsSignCreate;
import com.mashang.domain.entity.MsSign;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.MsSignHomeVo;
import com.mashang.domain.vo.MsSignVo;
import com.mashang.mapping.MsSignMapping;
import com.mashang.service.IMsSignService;
import com.mashang.service.IMsUserService;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.service.ISysUserService;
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

    @Autowired
    private ISysUserService sysUserService;


    @Operation(summary = "打卡首页(用户端)", description = "首页展示打卡参数")
    @GetMapping("/userList")
    public R<MsSignHomeVo> userList(@Validated Long userId) {
        Page<MsSignVo> page = msSignService.page(userId);
        Integer monthSignDay = msSignService.getMonthSignDay(userId);
        Integer continueSignDay = msSignService.getContinueSignDay(userId);

        MsSignHomeVo homeVo = new MsSignHomeVo();
        homeVo.setRecords(page.getRecords());
        homeVo.setMonthSignDay(monthSignDay);
        homeVo.setContinueSignDay(continueSignDay);

        return R.ok(homeVo);
    }

    @Operation(summary = "新增打卡",description = "打卡签到")
    @PostMapping("/create")
    public R<MsSignCreate> create(@RequestBody @Validated MsSignCreate msSignCreate) {
        MsSign create = MsSignMapping.INSTANCE.toCreate(msSignCreate);
        SysUser user = sysUserService.selectUserById(msSignCreate.getUserId());
        //获取创建人
        create.setCreateBy(user.getUserName());
        create.setUpdateBy(user.getUserName());
        //获取创建时间
        long milliTs = System.currentTimeMillis();
        Date fullDate = new Date(milliTs);

// 日期部分：把时分秒清零
        Date dateOnly = DateUtils.parseDate(DateUtils.parseDateToStr("yyyy-MM-dd", fullDate));
// 时间部分：拼1970‑01‑01 + 当前时分秒
        String timeStr = DateUtils.parseDateToStr("HH:mm:ss", fullDate);
        Date timeOnly = DateUtils.parseDate("1970-01-01 " + timeStr);
        create.setCreateTime(new Date(milliTs));
        create.setUpdateTime(new Date(milliTs));
        create.setSignDate(dateOnly);
        create.setSignTime(timeOnly);
        return msSignService.save(create) ? R.ok() : R.fail();
    }
}
