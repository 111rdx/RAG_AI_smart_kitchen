package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mashang.domain.dto.MsUserLoginByCodeDto;
import com.mashang.domain.dto.MsUserLoginByPwdDto;
import com.mashang.domain.dto.MsUserRegisterDto;
import com.mashang.domain.dto.MsUserSendCodeDto;
import com.mashang.domain.entity.*;
import com.mashang.domain.vo.*;
import com.mashang.mapper.MsUserMapper;
import com.mashang.mapping.MsFeedMapping;
import com.mashang.mapping.MsRecipeMapping;
import com.mashang.mapping.MsUserMapping;
import com.mashang.service.*;
import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.system.mapper.SysUserMapper;
import com.ruoyi.system.service.ISysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/msUserUser")
@Tag(name = "用户端登录注册模块")
public class MsUserUserController extends BaseController {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private IMsUserFollowService msUserFollowService;

    @Autowired
    private IMsContentInteractionService msContentInteractionService;

    @Autowired
    private IMsFeedService msFeedService;

    @Autowired
    private IMsRecipeService msRecipeService;

    private final RedisTemplate<String,String> redisTemplate;

    private static final String APP_SMS_CODE_KEY = "app:sms:code:";

    @Value("${app.debug-code:false}")
    private boolean debugCode;

    public MsUserUserController(RedisTemplate<String, String> redisTemplate,
                                MsUserAuthService msUserAuthService) {
        this.redisTemplate = redisTemplate;
        this.msUserAuthService = msUserAuthService;
    }

    @Operation(summary = "用户首页(用户端)", description = "首页展示用户参数")
    @GetMapping("/userList")
    public R<MsUserUserVo> userDetails() {
        SysUser user = sysUserService.selectUserById(AppSecurityUtils.getAppUserId());
        MsUserUserVo vo = MsUserMapping.INSTANCE.toUserVo(user);
        LambdaQueryWrapper<MsUserFollow> lqw1 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsUserFollow> lqw2 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsContentInteraction> lqw3 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsFeed> lqw4 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsRecipe> lqw5 = new LambdaQueryWrapper<>();
        lqw1.eq(MsUserFollow::getFollowerId, AppSecurityUtils.getAppUserId());
        lqw2.eq(MsUserFollow::getFollowedId, AppSecurityUtils.getAppUserId());
        lqw3.eq(MsContentInteraction::getUserId, AppSecurityUtils.getAppUserId());
        lqw3.eq(MsContentInteraction::getActionType,"0");
        lqw4.eq(MsFeed::getAuthorId, AppSecurityUtils.getAppUserId());
        lqw5.eq(MsRecipe::getAuthorId, AppSecurityUtils.getAppUserId());
        long count = msFeedService.count(lqw4) + msRecipeService.count(lqw5);
        vo.setCollectCount(msUserFollowService.count(lqw1));
        vo.setFansCount(msUserFollowService.count(lqw2));
        vo.setLikeCount(msContentInteractionService.count(lqw3));
        vo.setWorkCount(count);
        return R.ok(vo);
    }

    @Operation(summary = "查看其它用户首页", description = "首页展示用户参数")
    @GetMapping("/otherUserList")
    public AjaxResult otherUserDetails(@RequestParam @Validated Long userId) {
        if(AppSecurityUtils.getAppUserId().equals(userId)) {
            return AjaxResult.error("这个是本用户非其他用户");
        }
        SysUser user = sysUserService.selectUserById(userId);
        MsUserUserVo vo = MsUserMapping.INSTANCE.toUserVo(user);
        LambdaQueryWrapper<MsUserFollow> lqw1 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsUserFollow> lqw2 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsContentInteraction> lqw3 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsFeed> lqw4 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsRecipe> lqw5 = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<MsUserFollow> lqw6 = new LambdaQueryWrapper<>();
        lqw1.eq(MsUserFollow::getFollowerId, userId);
        lqw2.eq(MsUserFollow::getFollowedId, userId);
        lqw3.eq(MsContentInteraction::getUserId, userId);
        lqw3.eq(MsContentInteraction::getActionType,"0");
        lqw4.eq(MsFeed::getAuthorId, userId);
        lqw4.orderByDesc(MsFeed::getCreateTime);
        lqw5.eq(MsRecipe::getAuthorId, userId);
        lqw5.orderByDesc(MsRecipe::getCreateTime);
        lqw6.eq(MsUserFollow::getFollowerId,AppSecurityUtils.getAppUserId());
        lqw6.eq(MsUserFollow::getFollowedId,userId);
        String follow = null;
        if(msUserFollowService.getOne(lqw6) != null){
             follow = "已关注该用户";
        }else {
             follow = "未关注该用户";
        }
        long count = msFeedService.count(lqw4) + msRecipeService.count(lqw5);
        vo.setCollectCount(msUserFollowService.count(lqw1));
        vo.setFansCount(msUserFollowService.count(lqw2));
        vo.setLikeCount(msContentInteractionService.count(lqw3));
        vo.setWorkCount(count);
        Page<MsFeed> pageFeed = msFeedService.page(new Page<>(1,100000),lqw4);
        Page<MsFeedUserVo> feed = MsFeedMapping.INSTANCE.toUserPage(pageFeed);
        Page<MsRecipe> pageRecipe = msRecipeService.page(new Page<>(1,100000),lqw5);
        Page<MsRecipeUserVo> recipe = MsRecipeMapping.INSTANCE.toUserPage(pageRecipe);
        return AjaxResult.success(vo)
                .put("动态",feed)
                .put("菜谱",recipe)
                .put("关注情况",follow);
    }
    @Resource
    private MsUserAuthService msUserAuthService;

    @Resource
    private AppTokenService appTokenService;

    @Resource
    private MsUserMapper msUserMapper;

    @Operation(summary = "密码登录")
    @PostMapping("/loginByPwd")
    public AjaxResult loginByPwd(@RequestBody @Validated MsUserLoginByPwdDto dto) {
        AppLoginUser loginUser = msUserAuthService.loginByPassword(dto);

        String token = appTokenService.createToken(loginUser);

        //=====必须增加这一行，把用户对象写入redis====
        appTokenService.setLoginUser(loginUser,token);

        AppLoginRespVo resp = new AppLoginRespVo();
        resp.setToken(token);
        resp.setUserId(loginUser.getUserId());
        resp.setPhone(loginUser.getPhone());
        resp.setNickName(loginUser.getNickName());

        return AjaxResult.success(resp);
    }

    @Operation(summary = "验证码登录")
    @PostMapping("/loginByCode")
    public AjaxResult loginByCode(@RequestBody @Validated MsUserLoginByCodeDto dto) {
        AppLoginUser loginUser = msUserAuthService.loginByCode(dto);

        String token = appTokenService.createToken(loginUser);

        //=====必须增加这一行，把用户对象写入redis====
        appTokenService.setLoginUser(loginUser,token);

        AppLoginRespVo resp = new AppLoginRespVo();
        resp.setToken(token);
        resp.setUserId(loginUser.getUserId());
        resp.setPhone(loginUser.getPhone());
        resp.setNickName(loginUser.getNickName());

        return AjaxResult.success(resp);
    }

    @Operation(summary = "用户注册")
    @PostMapping("/register")
    public AjaxResult register(@RequestBody @Validated MsUserRegisterDto dto) {
        AppLoginUser loginUser = msUserAuthService.register(dto);

        String token = appTokenService.createToken(loginUser);

        //=====必须增加这一行，把用户对象写入redis====
        appTokenService.setLoginUser(loginUser,token);

        AppLoginRespVo resp = new AppLoginRespVo();
        resp.setToken(token);
        resp.setUserId(loginUser.getUserId());
        resp.setUsername(loginUser.getUsername());
        resp.setPhone(loginUser.getPhone());
        resp.setNickName(loginUser.getNickName());

        return AjaxResult.success(resp);
    }

    @Operation(summary = "获取验证码")
    @PostMapping("/getSmsCode")
    public AjaxResult getSmsCode(@RequestBody @Validated MsUserSendCodeDto dto,
                                 @Validated boolean debugCode) {
        msUserAuthService.sendSmsCode(dto);
        if(debugCode){
            //需要读取刚刚存入redis的验证码返回给前端调试
            String code = redisTemplate.opsForValue().get(APP_SMS_CODE_KEY + dto.getPhone());
            return AjaxResult.success(code);
        }
        return AjaxResult.success("验证码已发送");
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public AjaxResult logout(HttpServletRequest request) {
        String token = request.getHeader("Authorization");

        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        appTokenService.deleteToken(token);

        return AjaxResult.success("退出成功");
    }

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/info")
    public AjaxResult info() {
        Long userId = AppSecurityUtils.getAppUserId();

        if (userId == null) {
            return AjaxResult.error(401, "未登录");
        }

        SysUser user = msUserMapper.selectByPhone(AppSecurityUtils.getAppPhone());

        MsUserInfoVo vo = new MsUserInfoVo();
        BeanUtils.copyProperties(user, vo);

        return AjaxResult.success(vo);
    }

    @Operation(summary = "导入头像",description = "用于用户上传头像")
    @PostMapping("/batchImage")
    public AjaxResult batchUploadImage(@RequestParam @Validated String avatarUrl) {
        if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
            return AjaxResult.error("头像链接不能为空");
        }
        avatarUrl = avatarUrl.trim();
        if (!avatarUrl.startsWith("http://") && !avatarUrl.startsWith("https://")) {
            return AjaxResult.error("头像必须是http/https线上图片地址");
        }
        try {
            Long userId = AppSecurityUtils.getAppUserId();
            SysUser sysUser = sysUserService.selectUserById(userId);
            if (sysUser == null) {
                return AjaxResult.error("登录用户不存在");
            }
            sysUser.setRegion(avatarUrl);
            int rows = sysUserService.updateUser(sysUser);
            if (rows <= 0) {
                return AjaxResult.error("头像更新失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return AjaxResult.error("设置头像失败：" + e.getMessage());
        }
        return AjaxResult.success("头像设置成功", avatarUrl);
    }

    @Operation(summary = "获取原签名",description = "用于用户修改签名")
    @PostMapping("/getSignature")
    public R getSignature(){
        SysUser sysUser = sysUserService.selectUserById(AppSecurityUtils.getAppUserId());
        System.out.println(sysUser.getSignature());
        return R.ok(sysUser.getSignature());
    }

    @Operation(summary = "上传签名",description = "用于用户上传签名")
    @PostMapping("/setSignature")
    public R setSignature(String signature){
        // 获取登录app用户id，查询用户
        SysUser sysUser = sysUserService.selectUserById(AppSecurityUtils.getAppUserId());
        sysUser.setSignature(signature);
        // RuoYi原生更新用户方法 updateUser
        int rows = sysUserService.updateUser(sysUser);
        return rows > 0 ? R.ok() : R.fail();
    }

    @Operation(summary = "查询所有用户(暂时)", description = "发起私信拉群成员用")
    @GetMapping("/all")
    public TableDataInfo<MsUserUserVo> all() {
        // 封装查询条件，使用SysUser实体，对应mapper.xml的查询
        SysUser query = new SysUser();
        // 调用系统原有mapper方法 selectUserList
        List<SysUser> sysUserList = sysUserMapper.selectUserList(query);
        // mapstruct转换
        List<MsUserVo> result = MsUserMapping.INSTANCE.toVoList(sysUserList);

        Long currentAppUserId = AppSecurityUtils.getAppUserId();
        // ✅ 使用迭代器安全删除元素，避免ConcurrentModificationException
        Iterator<MsUserVo> iterator = result.iterator();
        while (iterator.hasNext()) {
            MsUserVo msUserVo = iterator.next();
            // 移除当前登录用户自己
            if (msUserVo.getUserId().equals(AppSecurityUtils.getAppUserId())) {
                iterator.remove();
                continue;
            }
            // ✅ 每一次循环新建Wrapper对象，条件不会累积！
            LambdaQueryWrapper<MsContentInteraction> lqw3 = new LambdaQueryWrapper<>();
            LambdaQueryWrapper<MsFeed> lqw4 = new LambdaQueryWrapper<>();
            LambdaQueryWrapper<MsRecipe> lqw5 = new LambdaQueryWrapper<>();

            lqw3.eq(MsContentInteraction::getUserId, msUserVo.getUserId());
            lqw3.eq(MsContentInteraction::getActionType, "1");
            lqw4.eq(MsFeed::getAuthorId, msUserVo.getUserId());
            lqw5.eq(MsRecipe::getAuthorId, msUserVo.getUserId());

            long count = msFeedService.count(lqw4) + msRecipeService.count(lqw5);
            msUserVo.setWorkCount(count);
            msUserVo.setCollectCount(msContentInteractionService.count(lqw3));
        }
        return getDataTable(result);
    }

    @Resource
    private ObjectMapper objectMapper;
    @Operation(summary = "查询动态菜谱标签")
    @GetMapping("/tags")
    public AjaxResult tags() throws JsonProcessingException {
        Set<String> tagsFeed;
        Set<String> tagsRecipe;
        tagsFeed = collectFeedTags();
        tagsRecipe = collectRecipeTags();
        return AjaxResult.success("动态标签", tagsFeed)
                .put("菜谱标签", tagsRecipe);
    }

    private Set<String> collectFeedTags() throws JsonProcessingException {
        Set<String> tagSet = new HashSet<>();
        long pageNum = 1;
        long pageSize = 500;
        Page<MsFeed> page;
        do {
            page = msFeedService.page(
                    new Page<>(pageNum, pageSize),
                    Wrappers.lambdaQuery(MsFeed.class)
                            .isNotNull(MsFeed::getTopicsJson)
                            // 只查询topicsJson这一列
                            .select(MsFeed::getTopicsJson)
            );
            for (MsFeed feed : page.getRecords()) {
                if(feed.getTopicsJson() == null) continue;
                Set<String> itemTags = objectMapper.readValue(feed.getTopicsJson(), new TypeReference<Set<String>>() {});
                tagSet.addAll(itemTags);
            }
            pageNum++;
        } while (page.hasNext());
        return tagSet;
    }

    private Set<String> collectRecipeTags() throws JsonProcessingException {
        Set<String> tagSet = new HashSet<>();
        long pageNum = 1;
        long pageSize = 500;
        Page<MsRecipe> page;
        do {
            page = msRecipeService.page(
                    new Page<>(pageNum, pageSize),
                    Wrappers.lambdaQuery(MsRecipe.class)
                            .isNotNull(MsRecipe::getTagsJson)
                            .select(MsRecipe::getTagsJson)
            );
            for (MsRecipe recipe : page.getRecords()) {
                if(recipe.getTagsJson() == null) continue;
                Set<String> itemTags = objectMapper.readValue(recipe.getTagsJson(), new TypeReference<Set<String>>() {});
                tagSet.addAll(itemTags);
            }
            pageNum++;
        } while (page.hasNext());
        return tagSet;
    }
}
