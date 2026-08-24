package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsContentInteraction;
import com.mashang.domain.entity.MsFeed;
import com.mashang.domain.entity.MsPunish;
import com.mashang.domain.entity.MsRecipe;
import com.mashang.domain.query.MsUserQuery;
import com.mashang.domain.vo.MsUserVo;
import com.mashang.mapping.MsUserMapping;
import com.mashang.service.*;
import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.PageQuery;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.mapper.SysUserMapper;
import com.ruoyi.system.service.ISysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/msUser")
@Tag(name = "管理端用户管理模块")
public class MsUserController extends BaseController {

    @Autowired
    private IMsFeedService msFeedService;

    @Autowired
    private IMsRecipeService msRecipeService;

    @Autowired
    private IMsContentInteractionService msContentInteractionService;

    @Autowired
    private IMsPunishService msPunishService;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Operation(summary = "用户首页", description = "首页展示用户参数")
    @GetMapping("/list")
    public TableDataInfo<MsUserVo> list(PageQuery pageQuery ,MsUserQuery msUserQuery) {
        LambdaQueryWrapper<MsContentInteraction> lqw3 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsFeed> lqw4 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsRecipe> lqw5 = new LambdaQueryWrapper<>();
        // RuoYi PageHelper分页，必须写查询前面
        startPage();
        // 封装查询条件，使用SysUser实体，对应mapper.xml的查询
        SysUser query = new SysUser();
        query.setNickName(msUserQuery.getNickName());
        query.setPhonenumber(msUserQuery.getPhonenumber());
        // 调用系统原有mapper方法 selectUserList
        List<SysUser> sysUserList = sysUserMapper.selectUserList(query);
        // mapstruct转换
        List<MsUserVo> result = MsUserMapping.INSTANCE.toVoList(sysUserList);
        for (MsUserVo msUserVo : result) {
            lqw3.eq(MsContentInteraction::getUserId, msUserVo.getUserId());
            lqw3.eq(MsContentInteraction::getActionType,"1");
            lqw4.eq(MsFeed::getAuthorId, msUserVo.getUserId());
            lqw5.eq(MsRecipe::getAuthorId, msUserVo.getUserId());
            long count = msFeedService.count(lqw4) + msRecipeService.count(lqw5);
            msUserVo.setWorkCount(count);
            msUserVo.setCollectCount(msContentInteractionService.count(lqw3));
        }
        return getDataTable(result);
    }

    @Operation(summary = "用户封禁", description = "管理端对用户进行封禁操作")
    @GetMapping("/{userId}/ban")
    public R ban(@RequestParam @Validated @PathVariable Long userId,
                 @RequestParam @Validated String punishType,
                 @RequestParam @Validated String punishReason,
                 @RequestParam @Validated String punishDuration) {
        MsPunish byId = new MsPunish();
        byId.setUserId(userId);
        byId.setOperatorId(getUserId());
        long milliTs = System.currentTimeMillis();
        byId.setCreateTime(new Date(milliTs));
        byId.setUpdateTime(new Date(milliTs));
        byId.setPunishStartTime(new Date(milliTs));
        byId.setPunishType(punishType);
        byId.setPunishReason(punishReason);
        byId.setPunishDuration(punishDuration);
        if ("3".equals(punishDuration)) {
            // 永久封禁：到期时间为null
            byId.setPunishEndTime(null);
        } else if ("1".equals(punishDuration)) {
            // 当前毫秒 + 7天毫秒数：7 * 24 * 60 * 60 *1000
            long endMilliTs = milliTs + 7L * 24 * 60 * 60 * 1000;
            byId.setPunishEndTime(new Date(endMilliTs));
        } else if ("2".equals(punishDuration)) {
            long endMilliTs = milliTs + 30L * 24 * 60 * 60 * 1000;
            byId.setPunishEndTime(new Date(endMilliTs));
        }
        SysUser sysUser = sysUserService.selectUserById(getUserId());
        sysUser.setStatus("1");
        return msPunishService.updateById(byId) ? R.ok() : R.fail();
    }
    @Operation(summary = "用户解禁", description = "管理端对用户解除封禁操作")
    @GetMapping("/{userId}/lift")
    public R lift(@RequestParam @Validated @PathVariable Long userId) {
        LambdaQueryWrapper<MsPunish> lqw = new LambdaQueryWrapper<>();
        lqw.eq(MsPunish::getUserId, userId);
        lqw.eq(MsPunish::getStatus, 1);

        // 2.查询所有生效的处罚记录
        List<MsPunish> punishList = msPunishService.list(lqw);
        if (punishList == null || punishList.isEmpty()) {
            // 没有生效封禁记录
            return R.fail("该用户没有被封禁");
        }

        // 3.循环把状态改为0 已解封
        for (MsPunish punish : punishList) {
            punish.setStatus(0L);
            punish.setOperatorId(getUserId());
        }
        SysUser sysUser = sysUserService.selectUserById(getUserId());
        sysUser.setStatus("0");
        // 4.批量更新
        return msPunishService.updateBatchById(punishList) ? R.ok() : R.fail();
    }
}
