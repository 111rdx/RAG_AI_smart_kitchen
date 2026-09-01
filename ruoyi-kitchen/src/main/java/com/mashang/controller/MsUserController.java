package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mashang.domain.entity.MsContentInteraction;
import com.mashang.domain.entity.MsFeed;
import com.mashang.domain.entity.MsPunish;
import com.mashang.domain.entity.MsRecipe;
import com.mashang.domain.entity.MsUserFollow;
import com.mashang.domain.query.MsUserQuery;
import com.mashang.domain.vo.MsUserDetail;
import com.mashang.domain.vo.MsUserVo;
import com.mashang.mapping.MsUserMapping;
import com.mashang.service.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.PageQuery;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.system.mapper.SysUserMapper;
import com.ruoyi.system.service.ISysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
    private IMsUserFollowService msUserFollowService;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Operation(summary = "用户首页", description = "首页展示用户参数")
    @GetMapping("/list")
    public TableDataInfo<MsUserVo> list(MsUserQuery msUserQuery) {
        // RuoYi PageHelper 分页拦截：自动从请求参数 pageNum/pageSize 读取分页信息
        startPage();
        // 封装查询条件，使用SysUser实体，对应mapper.xml的查询
        SysUser query = new SysUser();
        query.setNickName(msUserQuery.getNickName());
        query.setPhonenumber(msUserQuery.getPhonenumber());
        // 调用系统原有mapper方法 selectUserList（已被 PageHelper 拦截自动分页）
        List<SysUser> sysUserList = sysUserMapper.selectUserList(query);
        // 在 mapstruct 转换前先从 PageHelper 的 Page 中取 total（转换后 ArrayList 会丢失该信息）
        long total = new com.github.pagehelper.PageInfo<>(sysUserList).getTotal();
        // mapstruct转换
        List<MsUserVo> result = MsUserMapping.INSTANCE.toVoList(sysUserList);

        // 聚合统计作品数与收藏数，避免循环内逐个count导致的N+1慢查询
        QueryWrapper<MsFeed> feedCountWrapper = new QueryWrapper<>();
        feedCountWrapper.select("author_id AS authorId", "COUNT(*) AS cnt").groupBy("author_id");
        Map<Long, Long> feedCountMap = msFeedService.listMaps(feedCountWrapper).stream()
                .collect(Collectors.toMap(m -> ((Number) m.get("authorId")).longValue(), m -> ((Number) m.get("cnt")).longValue()));

        QueryWrapper<MsRecipe> recipeCountWrapper = new QueryWrapper<>();
        recipeCountWrapper.select("author_id AS authorId", "COUNT(*) AS cnt").groupBy("author_id");
        Map<Long, Long> recipeCountMap = msRecipeService.listMaps(recipeCountWrapper).stream()
                .collect(Collectors.toMap(m -> ((Number) m.get("authorId")).longValue(), m -> ((Number) m.get("cnt")).longValue()));

        QueryWrapper<MsContentInteraction> collectCountWrapper = new QueryWrapper<>();
        collectCountWrapper.select("user_id AS userId", "COUNT(*) AS cnt").eq("action_type", "1").groupBy("user_id");
        Map<Long, Long> collectCountMap = msContentInteractionService.listMaps(collectCountWrapper).stream()
                .collect(Collectors.toMap(m -> ((Number) m.get("userId")).longValue(), m -> ((Number) m.get("cnt")).longValue()));

        for (MsUserVo msUserVo : result) {
            msUserVo.setWorkCount(feedCountMap.getOrDefault(msUserVo.getUserId(), 0L)
                    + recipeCountMap.getOrDefault(msUserVo.getUserId(), 0L));
            msUserVo.setCollectCount(collectCountMap.getOrDefault(msUserVo.getUserId(), 0L));
        }
        return getDataTable(result, total);
    }

    @Operation(summary = "用户详情", description = "根据ID查询用户完整信息、统计数据与最近动态")
    @GetMapping("/{userId}/details")
    public R<MsUserDetail> details(@Validated @PathVariable Long userId) {
        SysUser sysUser = sysUserService.selectUserById(userId);
        if (sysUser == null) {
            return R.fail("用户不存在");
        }
        MsUserDetail detail = MsUserMapping.INSTANCE.toDetail(sysUser);

        // 作品数 = 动态数 + 菜谱数
        long feedCount = msFeedService.count(new LambdaQueryWrapper<MsFeed>().eq(MsFeed::getAuthorId, userId));
        long recipeCount = msRecipeService.count(new LambdaQueryWrapper<MsRecipe>().eq(MsRecipe::getAuthorId, userId));
        detail.setWorkCount(feedCount + recipeCount);

        // 粉丝数：被关注数量
        detail.setFansCount(msUserFollowService.count(
                new LambdaQueryWrapper<MsUserFollow>().eq(MsUserFollow::getFollowedId, userId)));

        // 收藏数：用户收藏行为数量
        detail.setCollectCount(msContentInteractionService.count(new LambdaQueryWrapper<MsContentInteraction>()
                .eq(MsContentInteraction::getUserId, userId)
                .eq(MsContentInteraction::getActionType, "1")));

        // 获赞数 = 动态获赞合计 + 菜谱获赞合计
        QueryWrapper<MsFeed> feedLikeWrapper = new QueryWrapper<>();
        feedLikeWrapper.select("IFNULL(SUM(like_count), 0) AS total").eq("author_id", userId);
        long feedLikes = ((Number) msFeedService.listMaps(feedLikeWrapper).get(0).get("total")).longValue();

        QueryWrapper<MsRecipe> recipeLikeWrapper = new QueryWrapper<>();
        recipeLikeWrapper.select("IFNULL(SUM(like_count), 0) AS total").eq("author_id", userId);
        long recipeLikes = ((Number) msRecipeService.listMaps(recipeLikeWrapper).get(0).get("total")).longValue();
        detail.setLikeCount(feedLikes + recipeLikes);

        // 最近动态：最近发布的动态与菜谱按时间倒序合并取前5条
        List<AbstractMap.SimpleEntry<Date, String>> pairs = new ArrayList<>();
        LambdaQueryWrapper<MsFeed> feedWrapper = new LambdaQueryWrapper<>();
        feedWrapper.eq(MsFeed::getAuthorId, userId).orderByDesc(MsFeed::getPublishedTime).last("LIMIT 3");
        for (MsFeed feed : msFeedService.list(feedWrapper)) {
            Date time = feed.getPublishedTime() != null ? feed.getPublishedTime() : feed.getCreateTime();
            String content = feed.getContent();
            if (content != null && content.length() > 20) {
                content = content.substring(0, 20) + "…";
            }
            pairs.add(new AbstractMap.SimpleEntry<>(time, "发布了动态「" + content + "」"));
        }
        LambdaQueryWrapper<MsRecipe> recipeWrapper = new LambdaQueryWrapper<>();
        recipeWrapper.eq(MsRecipe::getAuthorId, userId).orderByDesc(MsRecipe::getPublishedTime).last("LIMIT 3");
        for (MsRecipe recipe : msRecipeService.list(recipeWrapper)) {
            Date time = recipe.getPublishedTime() != null ? recipe.getPublishedTime() : recipe.getCreateTime();
            pairs.add(new AbstractMap.SimpleEntry<>(time, "发布了菜谱「" + recipe.getTitle() + "」"));
        }
        pairs.sort(Comparator.comparing(Map.Entry::getKey, Comparator.nullsLast(Comparator.reverseOrder())));
        detail.setRecentActivities(pairs.stream()
                .limit(5)
                .map(pair -> pair.getValue() + " · " + (pair.getKey() == null ? "" : DateUtils.parseDateToStr("yyyy-MM-dd", pair.getKey())))
                .collect(Collectors.toList()));
        return R.ok(detail);
    }

    @Operation(summary = "用户封禁", description = "管理端对用户进行封禁操作")
    @GetMapping("/{userId}/ban")
    public R ban(@Validated @PathVariable Long userId,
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
        SysUser sysUser = sysUserService.selectUserById(userId);
        sysUser.setStatus("1");
        sysUserService.updateUserStatus(sysUser);
        return msPunishService.save(byId) ? R.ok() : R.fail();
    }
    @Operation(summary = "用户解禁", description = "管理端对用户解除封禁操作")
    @GetMapping("/{userId}/lift")
    public R lift(@Validated @PathVariable Long userId) {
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
        SysUser sysUser = sysUserService.selectUserById(userId);
        sysUser.setStatus("0");
        sysUserService.updateUserStatus(sysUser);
        // 4.批量更新
        return msPunishService.updateBatchById(punishList) ? R.ok() : R.fail();
    }
}
