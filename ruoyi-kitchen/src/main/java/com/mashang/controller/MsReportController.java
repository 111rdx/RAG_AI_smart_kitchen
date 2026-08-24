//package com.mashang.controller;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
//import com.mashang.domain.create.MsReportCreate;
//import com.mashang.domain.entity.MsReport;
//import com.mashang.domain.entity.MsUser;
//import com.mashang.domain.query.MsReportQuery;
//import com.mashang.domain.vo.*;
//import com.mashang.mapping.MsReportMapping;
//import com.mashang.service.IMsReportService;
//import com.mashang.service.IMsUserService;
//import com.ruoyi.common.core.controller.BaseController;
//import com.ruoyi.common.core.domain.AjaxResult;
//import com.ruoyi.common.core.domain.R;
//import com.ruoyi.common.core.page.PageQuery;
//import com.ruoyi.common.core.page.TableDataInfo;
//import com.ruoyi.common.utils.DateUtils;
//import com.ruoyi.common.utils.SecurityUtils;
//import com.ruoyi.common.utils.StringUtils;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import org.apache.commons.lang3.RandomStringUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.validation.annotation.Validated;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.Date;
//
//@RestController
//@RequestMapping("/msReport")
//@Tag(name = "管理端举报模块")
//public class MsReportController extends BaseController {
//
//    @Autowired
//    private IMsReportService msReportService;
//
//    @Autowired
//    private IMsUserService msUserService;
//
//
//    @Operation(summary = "举报首页(管理端)", description = "首页展示举报参数")
//    @GetMapping("/list")
//    public AjaxResult list(PageQuery pageQuery, MsReportQuery msReportQuery) {
//        //首页参数
//        LambdaQueryWrapper<MsReport> lqw = new LambdaQueryWrapper<>();
//        lqw.like(StringUtils.isNotEmpty(msReportQuery.getStatus()),MsReport::getStatus,msReportQuery.getStatus());
//        lqw.like(StringUtils.isNotEmpty(msReportQuery.getTargetType()),MsReport::getTargetType,msReportQuery.getTargetType());
//        //根据创建时间倒序排列（Desc倒序，Asc正序）
//        lqw.orderByDesc(MsReport::getCreateTime);
//        Page<MsReport> page = msReportService.page(new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize()), lqw);
//        Page<MsReportVo> result = MsReportMapping.INSTANCE.topage(page);
//        TableDataInfo<MsReportVo> dataTable = getDataTable(result.getRecords(), result.getTotal());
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
//    @Operation(summary = "举报详情(管理端)", description = "根据ID查询单条举报完整信息")
//    @GetMapping("/details")
//    public R<MsReportDetail> details(@RequestParam @Validated Long reportId) {
//        MsReport report = msReportService.getById(reportId);
//        MsReportDetail detail = MsReportMapping.INSTANCE.toDetail(report);
//        return R.ok(detail);
//    }
//
//    @Operation(summary = "处理举报(发现违规)", description = "发现违规参数设置")
//    @GetMapping("/processing")
//    public R<MsReport> processing(@RequestParam @Validated Long reportId,
//                                  @RequestParam @Validated String handleResult,
//                                  @RequestParam @Validated String handleRemark,
//                                  @RequestParam @Validated String handleLimit) {
//        MsReport processing = msReportService.getById(reportId);
//        MsUser msUser = msUserService.getById(processing.getTargetUserId());
//        if(handleResult.equals("3")){
//            msUser.setStatus("1");
//        }
//        if(handleResult.equals("4")){
//            msUser.setStatus("2");
//        }
//        boolean b = msUserService.updateById(msUser);
//        processing.setHandleResult(handleResult);
//        processing.setHandleRemark(handleRemark);
//        processing.setHandleLimit(handleLimit);
//        return msReportService.updateById(processing)? R.ok() : R.fail();
//    }
//    @Operation(summary = "处理举报(未发现违规)", description = "未发现违规填充处罚结果说明")
//    @GetMapping("/unfind")
//    public R<MsReport> processing(@RequestParam @Validated Long reportId,
//                                  @RequestParam @Validated String handleRemark) {
//        MsReport processing = msReportService.getById(reportId);
//        processing.setHandleRemark(handleRemark);
//        processing.setHandleResult("1");
//        return msReportService.updateById(processing)? R.ok() : R.fail();
//    }
//
//
//}
