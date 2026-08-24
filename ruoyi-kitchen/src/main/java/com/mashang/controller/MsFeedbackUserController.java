package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.create.MsFeedbackCreate;
import com.mashang.domain.entity.MsFeedback;
import com.mashang.domain.query.MsFeedbackQuery;
import com.mashang.domain.vo.FeedbackStatVo;
import com.mashang.domain.vo.MsFeedbackVo;
import com.mashang.mapping.MsFeedbackMapping;
import com.mashang.service.IMsFeedbackService;
import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageQuery;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.file.FileUploadUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/msFeedbackUser")
@Tag(name = "用户端反馈模块")
public class MsFeedbackUserController extends BaseController {


    @Autowired
    private IMsFeedbackService msFeedbackService;

    @Operation(summary = "反馈首页", description = "首页展示反馈参数")
    @GetMapping("/list")
    public TableDataInfo<MsFeedbackVo> list(String status) {
        //首页参数
        LambdaQueryWrapper<MsFeedback> lqw = new LambdaQueryWrapper<>();
        lqw.eq(MsFeedback::getUserId,AppSecurityUtils.getAppUserId());
        lqw.like(StringUtils.isNotEmpty(status), MsFeedback::getStatus, status);
        //根据创建时间倒序排列（Desc倒序，Asc正序）
        lqw.orderByDesc(MsFeedback::getCreateTime);
        Page<MsFeedback> page = msFeedbackService.page(new Page<>(1, 1000), lqw);
        Page<MsFeedbackVo> result = MsFeedbackMapping.INSTANCE.topage(page);
        return getDataTable(result.getRecords(), result.getTotal());
    }

    @Operation(summary = "导入图片",description = "用于反馈导入截图")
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

    @Operation(summary = "新增反馈",description = "新增反馈")
    @PostMapping("/create")
    public R create(@RequestBody @Validated MsFeedbackCreate msFeedbackCreate) {
        MsFeedback create = MsFeedbackMapping.INSTANCE.toCreate(msFeedbackCreate);
        String nickName = AppSecurityUtils.getAppLoginUser().getNickName();
        //获取创建人
        create.setUserId(AppSecurityUtils.getAppUserId());
        create.setCreateBy(nickName);
        create.setUpdateBy(nickName);
        create.setUserName(nickName);
        //新增自动填充编号 时间串 yyyyMMddHHmmss + 4位随机数字
        String dateStr = DateUtils.dateTimeNow(DateUtils.YYYYMMDDHHMMSS);
        String randomNum = RandomStringUtils.insecure().nextNumeric(4);
        create.setFeedbackNo("FK" + dateStr + randomNum);
        //获取创建时间
        long milliTs = System.currentTimeMillis();
        create.setCreateTime(new Date(milliTs));
        create.setUpdateTime(new Date(milliTs));
        return msFeedbackService.save(create) ? R.ok() : R.fail();
    }
}
