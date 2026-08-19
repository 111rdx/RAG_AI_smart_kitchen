//package com.mashang.controller;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
//import com.mashang.domain.create.MsFeedCreate;
//import com.mashang.domain.entity.MsFeed;
//import com.mashang.domain.query.MsFeedQuery;
//import com.mashang.domain.vo.MsFeedVo;
//import com.mashang.mapping.MsFeedMapping;
//import com.mashang.service.IMsFeedService;
//import com.ruoyi.common.core.controller.BaseController;
//import com.ruoyi.common.core.domain.R;
//import com.ruoyi.common.core.page.PageQuery;
//import com.ruoyi.common.core.page.TableDataInfo;
//import com.ruoyi.common.utils.SecurityUtils;
//import com.ruoyi.common.utils.StringUtils;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.validation.annotation.Validated;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.Date;
//
//@RestController
//@RequestMapping("/msFeed")
//@Tag(name = "管理端动态模块")
//public class MsFeedController extends BaseController {
//
//    @Autowired
//    private IMsFeedService msFeedService;
//
//    @Operation(summary = "动态首页(管理端)", description = "首页展示动态参数")
//    @GetMapping("/list")
//    public TableDataInfo<MsFeedVo> list(PageQuery pageQuery, MsFeedQuery msFeedQuery) {
//        //首页参数
//        LambdaQueryWrapper<MsFeed> lqw = new LambdaQueryWrapper<>();
//        lqw.like(StringUtils.isNotEmpty(msFeedQuery.getAuditStatus()),MsFeed::getAuditStatus,msFeedQuery.getAuditStatus());
//        lqw.like(StringUtils.isNotEmpty(msFeedQuery.getContent()),MsFeed::getContent,msFeedQuery.getContent());
//        //根据创建时间倒序排列（Desc倒序，Asc正序）
//        lqw.orderByDesc(MsFeed::getCreateTime);
//        Page<MsFeed> page = msFeedService.page(new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize()), lqw);
//        Page<MsFeedVo> result = MsFeedMapping.INSTANCE.topage(page);
//        return getDataTable(result.getRecords(), result.getTotal());
//    }
//
//    @Operation(summary = "动态详情(管理端)", description = "根据ID查询单条动态完整信息")
//    @GetMapping("/details")
//    public R<MsFeedVo> details(@RequestParam @Validated Long reportId) {
//        MsFeed report = msFeedService.getById(reportId);
//        MsFeedVo detail = MsFeedMapping.INSTANCE.toVo(report);
//        return R.ok(detail);
//    }
//
//    @Operation(summary = "审核动态(审核通过)", description = "审核动态参数设置")
//    @GetMapping("/pass")
//    public R<MsFeed> pass(@RequestParam @Validated Long feedId,
//                          @RequestParam @Validated String auditStatus) {
//        MsFeed msFeed = msFeedService.getById(feedId);
//        msFeed.setAuditStatus(auditStatus);
//        return msFeedService.updateById(msFeed)? R.ok() : R.fail();
//    }
//
//    @Operation(summary = "审核动态(审核驳回)", description = "审核动态参数设置")
//    @GetMapping("/reject")
//    public R<MsFeed> reject(@RequestParam @Validated Long feedId,
//                            @RequestParam @Validated String auditStatus,
//                            @RequestParam @Validated String audit,
//                            @RequestParam @Validated String auditSta) {
//        MsFeed msFeed = msFeedService.getById(feedId);
//        msFeed.setAuditStatus(auditStatus);
//        return msFeedService.updateById(msFeed)? R.ok() : R.fail();
//    }
//}
