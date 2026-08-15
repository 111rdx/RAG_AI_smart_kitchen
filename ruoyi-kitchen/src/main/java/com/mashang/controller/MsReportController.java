//package com.mashang.controller;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
//import com.mashang.domain.entity.MsReport;
//import com.mashang.domain.query.MsReportQuery;
//import com.mashang.domain.vo.MsReportVo;
//import com.mashang.domain.vo.ReportStatVo;
//import com.mashang.mapping.MsReportMapping;
//import com.mashang.service.IMsReportService;
//import com.ruoyi.common.core.domain.AjaxResult;
//import com.ruoyi.common.core.page.PageQuery;
//import com.ruoyi.common.core.page.TableDataInfo;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import org.springframework.web.bind.annotation.*;
//import org.springframework.beans.factory.annotation.Autowired;
//import com.ruoyi.common.core.controller.BaseController;
//
//@RestController
//@RequestMapping("/msReport")
//@Tag(name = "举报模块")
//public class MsReportController extends BaseController {
//
//    @Autowired
//    private IMsReportService msReportService;
//
//
//    @Operation(summary = "举报首页", description = "首页展示举报参数")
//    @GetMapping("/list")
//    public AjaxResult list(PageQuery pageQuery, MsReportQuery msReportQuery) {
//        //首页参数
//        LambdaQueryWrapper<MsReport> lqw = new LambdaQueryWrapper<>();
//        //根据创建时间倒序排列（Desc倒序，Asc正序）
//        lqw.orderByDesc(MsReport::getCreateTime);
//        Page<MsReport> page = msReportService.page(new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize()), lqw);
//        Page<MsReportVo> result = MsReportMapping.INSTANCE.topage(page);
//        TableDataInfo dataTable = getDataTable(result.getRecords(), result.getTotal());
//        //首页总反馈数之类
//        ReportStatVo statVO = new ReportStatVo();
//        // 全部总数
//        statVO.setReportsNum(msReportService.count(lqw));
//        // 待处理 状态=0
//        LambdaQueryWrapper<MsReport> pendingWrapper = new LambdaQueryWrapper<>();
//        pendingWrapper.eq(MsReport::getHandleResult, 0);
//        statVO.setPendingNum(msReportService.count(pendingWrapper));
//        // 已回复 状态=1
//        LambdaQueryWrapper<MsReport> repliedWrapper = new LambdaQueryWrapper<>();
//        repliedWrapper.eq(MsReport::getHandleResult, 1);
//        statVO.setProcessedNum(msReportService.count(repliedWrapper));
//        return AjaxResult.success()
//                .put("pageDate",dataTable)
//                .put("statistics",statVO);
//    }
//
//}
