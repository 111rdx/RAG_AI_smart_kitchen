package com.mashang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsFeedback;
import com.mashang.domain.query.MsFeedbackQuery;
import com.mashang.domain.vo.FeedbackStatVo;
import com.mashang.domain.vo.MsFeedbackDetail;
import com.mashang.domain.vo.MsFeedbackVo;
import com.mashang.mapping.MsFeedbackMapping;
import com.mashang.service.IMsFeedbackService;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageQuery;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Date;


@RestController
@RequestMapping("/msFeedback")
@Tag(name = "管理端反馈模块")
public class MsFeedbackController extends BaseController {

    @Autowired
    private IMsFeedbackService msFeedbackService;

    @Operation(summary = "反馈首页", description = "首页展示反馈参数")
    @GetMapping("/list")
    public AjaxResult list(PageQuery pageQuery,MsFeedbackQuery msFeedbackQuery) {
        //首页参数
        LambdaQueryWrapper<MsFeedback> lqw = new LambdaQueryWrapper<>();
        lqw.like(StringUtils.isNotEmpty(msFeedbackQuery.getUserName()), MsFeedback::getUserName, msFeedbackQuery.getUserName());
        lqw.like(StringUtils.isNotEmpty(msFeedbackQuery.getContent()), MsFeedback::getContent, msFeedbackQuery.getContent());
        //根据创建时间倒序排列（Desc倒序，Asc正序）
        lqw.orderByDesc(MsFeedback::getCreateTime);
        Page<MsFeedback> page = msFeedbackService.page(new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize()), lqw);
        Page<MsFeedbackVo> result = MsFeedbackMapping.INSTANCE.topage(page);
        TableDataInfo dataTable = getDataTable(result.getRecords(), result.getTotal());
        //首页总反馈数之类
        FeedbackStatVo statVO = new FeedbackStatVo();
        // 全部总数
        statVO.setFeedbacksNum(msFeedbackService.count(lqw));
        // 待处理 状态=0
        LambdaQueryWrapper<MsFeedback> pendingWrapper = new LambdaQueryWrapper<>();
        pendingWrapper.eq(MsFeedback::getStatus, 0);
        statVO.setPendingNum(msFeedbackService.count(pendingWrapper));
        // 已回复 状态=1
        LambdaQueryWrapper<MsFeedback> repliedWrapper = new LambdaQueryWrapper<>();
        repliedWrapper.eq(MsFeedback::getStatus, 1);
        statVO.setRepliesNum(msFeedbackService.count(repliedWrapper));
        return AjaxResult.success()
                .put("pageDate",dataTable)
                .put("statistics",statVO);
    }

    @Operation(summary = "反馈详情", description = "根据ID查询单条反馈完整信息")
    @GetMapping("/{feedbackId}/details")
    public R<MsFeedbackDetail> details(@RequestParam @Validated @PathVariable Long feedbackId) {
        MsFeedback feedback = msFeedbackService.getById(feedbackId);
        MsFeedbackDetail detail = MsFeedbackMapping.INSTANCE.toDetail(feedback);
        return R.ok(detail);
    }

    @Operation(summary = "回复反馈(获取反馈内容)",description = "获取反馈内容")
    @GetMapping("/{feedbackId}/content")
    public R content(@RequestParam @Validated @PathVariable Long feedbackId) {
        MsFeedback byId = msFeedbackService.getById(feedbackId);
        //变为处理中，看了内容就处理中
        byId.setStatus("1");
        String content = byId.getContent();
        return R.ok(content);
    }
    @Operation(summary = "回复反馈(填充回复内容)",description = "填充回复内容")
    @PostMapping("/{feedbackId}/reply")
    public R reply(@RequestParam @Validated @PathVariable Long feedbackId,
                   @RequestParam @Validated String replyContent) {
        MsFeedback reply = msFeedbackService.getById(feedbackId);
        reply.setReplyContent(replyContent);
        reply.setReplyBy(SecurityUtils.getUsername());
        reply.setUpdateBy(SecurityUtils.getUsername());
        reply.setStatus("2");
        long milliTs = System.currentTimeMillis();
        reply.setReplyTime(new Date(milliTs));
        reply.setUpdateTime(new Date(milliTs));
        return msFeedbackService.updateById(reply) ? R.ok() : R.fail();
    }


}
