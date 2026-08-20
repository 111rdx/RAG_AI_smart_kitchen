package com.mashang.controller;

import com.mashang.domain.dto.MsUserLoginByCodeDto;
import com.mashang.domain.dto.MsUserLoginByPwdDto;
import com.mashang.domain.dto.MsUserRegisterDto;
import com.mashang.domain.dto.MsUserSendCodeDto;
import com.mashang.domain.entity.AppLoginUser;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.AppLoginRespVo;
import com.mashang.domain.vo.MsUserInfoVo;
import com.mashang.domain.vo.MsUserUserVo;
import com.mashang.mapper.MsUserMapper;
import com.mashang.mapping.MsUserMapping;
import com.mashang.service.AppTokenService;
import com.mashang.service.IMsUserService;
import com.mashang.service.MsUserAuthService;
import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.utils.file.FileUploadUtils;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/msUserUser")
@Tag(name = "用户端登录注册模块")
public class MsUserUserController extends BaseController {

    @Autowired
    private ISysUserService sysUserService;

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
    public R<MsUserUserVo> userDetails(@RequestParam @Validated Long userId) {
        SysUser user = sysUserService.selectUserById(userId);
        MsUserUserVo vo = MsUserMapping.INSTANCE.toUserVo(user);
        return R.ok(vo);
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
        String token = request.getHeader("App-Authorization");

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

    @Operation(summary = "导入头像·",description = "用于用户上传头像")
    @PostMapping("/batchImage")
    public AjaxResult batchUploadImage(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            return AjaxResult.error("请选择上传图片");
        }
        List<String> urlList = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                // 上传子目录 image，图片存 profile/image/xxx.jpg
                String filePath = FileUploadUtils.upload("image", file);
                String fullUrl = "/profile" + filePath;
                urlList.add(fullUrl);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return AjaxResult.error("部分图片上传失败：" + e.getMessage());
        }
        // 返回全部图片访问地址数组
        return AjaxResult.success("上传成功", urlList);
    }
}
