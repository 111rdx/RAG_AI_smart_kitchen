package com.ruoyi.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.ContentReportHandleRequest;
import com.ruoyi.domain.dto.ContentReportRequest;
import com.ruoyi.domain.entity.ContentComment;
import com.ruoyi.domain.entity.ContentReport;
import com.ruoyi.domain.entity.Feed;
import com.ruoyi.domain.entity.Recipe;
import com.ruoyi.domain.vo.ContentReportResponse;
import com.ruoyi.enums.community.CommentStatus;
import com.ruoyi.enums.community.FeedDeleteFlag;
import com.ruoyi.enums.community.ReportStatus;
import com.ruoyi.enums.community.ReportTargetType;
import com.ruoyi.mapper.ContentCommentMapper;
import com.ruoyi.mapper.ContentReportMapper;
import com.ruoyi.mapper.FeedMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.mapper.UserFollowMapper;
import com.ruoyi.mapping.ContentReportMapping;
import com.ruoyi.service.IContentReportService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContentReportServiceImpl implements IContentReportService
{
    private final ContentReportMapper reportMapper;
    private final FeedMapper feedMapper;
    private final RecipeMapper recipeMapper;
    private final ContentCommentMapper commentMapper;
    private final UserFollowMapper userFollowMapper;
    private final ContentReportMapping contentReportMapping;

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long create(Long reporterId, ContentReportRequest request)
    {
        ReportTargetType targetType = parseTargetType(request.getTargetType());
        ensureTargetExists(targetType, request.getTargetId());
        ContentReport report = contentReportMapping.toEntity(request);
        report.setReporterId(reporterId);
        report.setTargetType(targetType.getValue());
        report.setReason(request.getReason().trim());
        report.setDescription(trimToNull(request.getDescription()));
        report.setStatus(ReportStatus.PENDING.getValue());
        reportMapper.insert(report);
        return report.getReportId();
    }

    @Override
    public List<ContentReportResponse> listMine(Long reporterId)
    {
        return reportMapper.selectByReporterId(reporterId);
    }

    @Override
    public List<ContentReportResponse> listAdmin(String status)
    {
        if (status != null && !status.isBlank() && !ReportStatus.PENDING.matches(status)
                && !ReportStatus.PROCESSED.matches(status) && !ReportStatus.REJECTED.matches(status))
        {
            throw new ServiceException("举报状态不合法");
        }
        return reportMapper.selectAdminList(status);
    }

    @Override
    public ContentReportResponse getAdmin(Long reportId)
    {
        ContentReportResponse report = reportMapper.selectResponseById(reportId);
        if (report == null)
        {
            throw new ServiceException("举报不存在");
        }
        return report;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void handle(Long operatorId, Long reportId, ContentReportHandleRequest request)
    {
        ContentReport report = reportMapper.selectById(reportId);
        if (report == null)
        {
            throw new ServiceException("举报不存在");
        }
        if (!ReportStatus.PENDING.matches(report.getStatus()))
        {
            throw new ServiceException("该举报已处理");
        }
        if ("HIDE".equals(request.getAction()))
        {
            hideTarget(parseTargetType(report.getTargetType()), report.getTargetId());
        }
        report.setStatus("HIDE".equals(request.getAction()) ? ReportStatus.PROCESSED.getValue()
                : ReportStatus.REJECTED.getValue());
        report.setHandleAction(request.getAction());
        report.setHandleRemark(trimToNull(request.getRemark()));
        report.setHandleBy(operatorId);
        report.setHandleTime(LocalDateTime.now());
        reportMapper.updateById(report);
    }

    private ReportTargetType parseTargetType(String value)
    {
        for (ReportTargetType type : ReportTargetType.values())
        {
            if (type.matches(value)) return type;
        }
        throw new ServiceException("举报对象类型不合法");
    }

    private void ensureTargetExists(ReportTargetType type, Long targetId)
    {
        switch (type)
        {
            case FEED -> {
                Feed feed = feedMapper.selectById(targetId);
                if (feed == null || !FeedDeleteFlag.NORMAL.matches(feed.getDelFlag())) throw new ServiceException("动态不存在");
            }
            case RECIPE -> {
                Recipe recipe = recipeMapper.selectById(targetId);
                if (recipe == null || !com.ruoyi.enums.recipe.RecipeDeleteFlag.NORMAL.matches(recipe.getDelFlag())) throw new ServiceException("菜谱不存在");
            }
            case COMMENT -> {
                ContentComment comment = commentMapper.selectById(targetId);
                if (comment == null || !CommentStatus.NORMAL.matches(comment.getStatus())) throw new ServiceException("评论不存在");
            }
            case USER -> {
                if (userFollowMapper.countUserById(targetId) == 0) throw new ServiceException("用户不存在");
            }
        }
    }

    private void hideTarget(ReportTargetType type, Long targetId)
    {
        switch (type)
        {
            case FEED -> {
                Feed feed = feedMapper.selectById(targetId);
                if (feed != null) { feed.setDelFlag(FeedDeleteFlag.DELETED.getValue()); feedMapper.updateById(feed); }
            }
            case RECIPE -> {
                Recipe recipe = recipeMapper.selectById(targetId);
                if (recipe != null) { recipe.setDelFlag(com.ruoyi.enums.recipe.RecipeDeleteFlag.DELETED.getValue()); recipeMapper.updateById(recipe); }
            }
            case COMMENT -> {
                ContentComment comment = commentMapper.selectById(targetId);
                if (comment != null) { comment.setStatus(CommentStatus.HIDDEN.getValue()); commentMapper.updateById(comment); }
            }
            case USER -> throw new ServiceException("用户举报请通过用户管理模块执行禁言或封禁");
        }
    }

    private String trimToNull(String value)
    {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
