//package com.mashang.controller;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
//import com.mashang.domain.create.MsFeedCreate;
//import com.mashang.domain.entity.MsFeed;
//import com.mashang.domain.vo.MsFeedUserVo;
//import com.mashang.domain.vo.MsReportUserDetail;
//import com.mashang.mapping.MsFeedMapping;
//import com.mashang.service.IMsFeedService;
//import com.ruoyi.common.core.controller.BaseController;
//import com.ruoyi.common.core.domain.AjaxResult;
//import com.ruoyi.common.core.domain.R;
//import com.ruoyi.common.core.page.PageQuery;
//import com.ruoyi.common.core.page.TableDataInfo;
//import com.ruoyi.common.utils.StringUtils;
//import com.ruoyi.common.utils.file.FileUploadUtils;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.validation.annotation.Validated;
//import org.springframework.web.bind.annotation.*;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.util.ArrayList;
//import java.util.Date;
//import java.util.List;
//
//@RestController
//@RequestMapping("/msFeedUser")
//@Tag(name = "用户端动态模块")
//public class MsFeedUserController extends BaseController {
//
//    @Autowired
//    private IMsFeedService msFeedService;
//
//    @Operation(summary = "我的动态(用户端)", description = "我的动态模块展示动态参数")
//    @GetMapping("/userList")
//    public TableDataInfo<MsFeedUserVo> userList(PageQuery pageQuery,
//                                                  String auditStatus,
//                                                  @Validated Long authorId) {
//        //首页参数
//        LambdaQueryWrapper<MsFeed> lqw = new LambdaQueryWrapper<>();
//        lqw.eq(MsFeed::getAuthorId, authorId);
//        lqw.like(StringUtils.isNotEmpty(auditStatus),MsFeed::getAuditStatus,auditStatus);
//        //根据创建时间倒序排列（Desc倒序，Asc正序）
//        lqw.orderByDesc(MsFeed::getCreateTime);
//        Page<MsFeed> page = msFeedService.page(new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize()), lqw);
////        Page<MsFeedUserVo> result = MsFeedMapping.INSTANCE.toUserpage(page);
//        return null;
//    }
//
//    @Operation(summary = "动态详情(用户端)", description = "根据ID查询单条动态完整信息")
//    @GetMapping("/userDetails")
//    public R<MsReportUserDetail> userDetails(@RequestParam @Validated Long feedId) {
//        MsFeed feed = msFeedService.getById(feedId);
//        return R.ok();
//    }
//
//    @Operation(summary = "新增动态",description = "发布动态")
//    @PostMapping("/create")
//    public R<MsFeedCreate> create(@RequestBody @Validated MsFeedCreate msFeedCreate) {
//        MsFeed create = MsFeedMapping.INSTANCE.toCreate(msFeedCreate);
//        //获取创建时间
//        long milliTs = System.currentTimeMillis();
//        create.setCreateTime(new Date(milliTs));
//        create.setUpdateTime(new Date(milliTs));
//        return msFeedService.save(create) ? R.ok() : R.fail();
//    }
//
//    @Operation(summary = "导入图片",description = "用于动态导入截图")
//    @PostMapping("/batchImage")
//    public AjaxResult batchUploadImage(MultipartFile[] files) {
//        if (files == null || files.length == 0) {
//            return AjaxResult.error("请选择上传图片");
//        }
//        List<String> urlList = new ArrayList<>();
//        try {
//            for (MultipartFile file : files) {
//                // 上传子目录 image，图片存 profile/image/xxx.jpg
//                String filePath = FileUploadUtils.upload("image", file);
//                String fullUrl = "/profile" + filePath;
//                urlList.add(fullUrl);
//            }
//        } catch (Exception e) {
//            e.printStackTrace();
//            return AjaxResult.error("部分图片上传失败：" + e.getMessage());
//        }
//        // 返回全部图片访问地址数组
//        return AjaxResult.success("上传成功", urlList);
//    }
//}
