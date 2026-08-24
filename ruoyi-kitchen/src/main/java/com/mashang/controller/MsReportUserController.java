//package com.mashang.controller;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
//import com.mashang.domain.create.MsReportCreate;
//import com.mashang.domain.entity.MsReport;
//import com.mashang.domain.vo.MsReportUserDetail;
//import com.mashang.domain.vo.MsReportUserVo;
//import com.mashang.mapping.MsReportMapping;
//import com.mashang.service.IMsReportService;
//import com.mashang.service.utils.AppSecurityUtils;
//import com.ruoyi.common.core.controller.BaseController;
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
//@RequestMapping("/msReportUser")
//@Tag(name = "用户端举报模块")
//public class MsReportUserController extends BaseController {
//
//    @Autowired
//    private IMsReportService msReportService;
//
//    @Operation(summary = "举报首页(用户端)", description = "首页展示举报参数")
//    @GetMapping("/userList")
//    public TableDataInfo<MsReportUserVo> userList(PageQuery pageQuery, String status) {
//        //首页参数
//        LambdaQueryWrapper<MsReport> lqw = new LambdaQueryWrapper<>();
//        lqw.eq(MsReport::getReporterId,AppSecurityUtils.getAppUserId());
//        lqw.like(StringUtils.isNotEmpty(status),MsReport::getStatus,status);
//        //根据创建时间倒序排列（Desc倒序，Asc正序）
//        lqw.orderByDesc(MsReport::getCreateTime);
//        Page<MsReport> page = msReportService.page(new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize()), lqw);
//        Page<MsReportUserVo> result = MsReportMapping.INSTANCE.toUserpage(page);
//        return getDataTable(result.getRecords(), result.getTotal());
//    }
//
//    @Operation(summary = "举报详情(用户端)", description = "根据ID查询单条举报完整信息")
//    @GetMapping("/userDetails")
//    public R<MsReportUserDetail> userDetails() {
//        MsReport report = msReportService.getById(AppSecurityUtils.getAppUserId());
//        MsReportUserDetail detail = MsReportMapping.INSTANCE.toUserDetail(report);
//        return R.ok(detail);
//    }
//
//    @Operation(summary = "新增举报",description = "新增举报")
//    @PostMapping("/create")
//    public R<MsReportCreate> create(@RequestBody @Validated MsReportCreate msReportCreate) {
//        MsReport create = MsReportMapping.INSTANCE.toCreate(msReportCreate);
//        //获取创建人
//        create.setCreateBy(AppSecurityUtils.getAppLoginUser().getNickName());
//        create.setUpdateBy(AppSecurityUtils.getAppLoginUser().getNickName());
//        //新增自动填充编号 时间串 yyyyMMddHHmmss + 4位随机数字
//        String dateStr = DateUtils.dateTimeNow(DateUtils.YYYYMMDDHHMMSS);
//        String randomNum = RandomStringUtils.insecure().nextNumeric(4);
//        create.setReportNo("JB" + dateStr + randomNum);
//        //获取创建时间
//        long milliTs = System.currentTimeMillis();
//        create.setCreateTime(new Date(milliTs));
//        create.setUpdateTime(new Date(milliTs));
//        return msReportService.save(create) ? R.ok() : R.fail();
//    }
//}
