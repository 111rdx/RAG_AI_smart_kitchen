package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.query.MsUserQuery;
import com.mashang.domain.vo.MsUserVo;
import com.mashang.mapping.MsUserMapping;
import com.mashang.service.IMsUserService;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.PageQuery;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.service.ISysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/msUser")
@Tag(name = "管理端用户管理模块")
public class MsUserController extends BaseController {

    @Autowired
    private IMsUserService msUserService;

    @Autowired
    private ISysUserService sysUserService;

    @Operation(summary = "用户首页", description = "首页展示用户参数")
    @GetMapping("/list")
    public TableDataInfo<MsUserVo> list(PageQuery pageQuery ,MsUserQuery msUserQuery) {
        LambdaQueryWrapper<SysUser> lqw = new LambdaQueryWrapper<>();
        lqw.like(StringUtils.isNotEmpty(msUserQuery.getNickName()), SysUser::getNickName, msUserQuery.getNickName());
        lqw.like(StringUtils.isNotEmpty(msUserQuery.getPhonenumber()), SysUser::getPhonenumber, msUserQuery.getPhonenumber());
        lqw.orderByDesc(SysUser::getCreateTime);
        Page<SysUser> page = sysUserService.page(new Page<>(pageQuery.getPageNum(),pageQuery.getPageSize()),lqw);
        Page<MsUserVo> result = MsUserMapping.INSTANCE.page(page);
        return getDataTable(result.getRecords(), result.getTotal());
    }

}
