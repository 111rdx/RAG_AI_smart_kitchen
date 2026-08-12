package com.ruoyi.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.FeedCommentRequest;
import com.ruoyi.domain.entity.ContentComment;
import com.ruoyi.domain.vo.FeedCommentResponse;
import com.ruoyi.domain.vo.FeedRecord;
import com.ruoyi.enums.community.CommentStatus;
import com.ruoyi.enums.community.ContentActionType;
import com.ruoyi.enums.community.ContentTargetType;
import com.ruoyi.mapper.ContentCommentMapper;
import com.ruoyi.mapper.ContentInteractionMapper;
import com.ruoyi.mapper.FeedMapper;
import com.ruoyi.service.IFeedCommentService;
import com.ruoyi.service.INotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FeedCommentServiceImpl implements IFeedCommentService
{
    private static final long ROOT_COMMENT_ID = 0L;

    private final FeedMapper feedMapper;
    private final ContentCommentMapper commentMapper;
    private final ContentInteractionMapper interactionMapper;
    private final INotificationService notificationService;

    @Override
    public List<FeedCommentResponse> listComments(Long feedId, Long userId)
    {
        requirePublicFeed(feedId);
        List<FeedCommentResponse> rootComments = commentMapper.selectFeedRootComments(feedId, userId);
        if (rootComments.isEmpty())
        {
            return rootComments;
        }
        List<Long> rootCommentIds = rootComments.stream().map(FeedCommentResponse::getCommentId).toList();
        Map<Long, List<FeedCommentResponse>> repliesByParent = commentMapper.selectFeedReplies(feedId, rootCommentIds, userId)
                .stream().collect(Collectors.groupingBy(FeedCommentResponse::getParentCommentId));
        for (FeedCommentResponse rootComment : rootComments)
        {
            rootComment.setReplies(repliesByParent.getOrDefault(rootComment.getCommentId(), Collections.emptyList()));
        }
        return rootComments;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long createComment(Long feedId, Long userId, FeedCommentRequest request)
    {
        FeedRecord feed = requirePublicFeed(feedId);
        ContentComment comment = new ContentComment();
        comment.setTargetType(ContentTargetType.FEED.getValue());
        comment.setTargetId(feedId);
        comment.setUserId(userId);
        comment.setParentCommentId(ROOT_COMMENT_ID);
        comment.setContent(request.getContent().trim());
        comment.setLikeCount(0);
        comment.setStatus(CommentStatus.NORMAL.getValue());
        if (request.getReplyCommentId() != null)
        {
            ContentComment repliedComment = requireNormalComment(feedId, request.getReplyCommentId());
            comment.setParentCommentId(repliedComment.getParentCommentId() == ROOT_COMMENT_ID
                    ? repliedComment.getCommentId() : repliedComment.getParentCommentId());
            comment.setReplyUserId(repliedComment.getUserId());
        }
        commentMapper.insert(comment);
        feedMapper.increaseCommentCount(feedId);
        Long recipientId = comment.getReplyUserId() == null ? feed.getAuthorId() : comment.getReplyUserId();
        if (!userId.equals(recipientId))
        {
            notificationService.create(recipientId, "FEED_COMMENT", "动态有了新评论", "你的动态收到了新的评论", "FEED", feedId);
        }
        return comment.getCommentId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteComment(Long feedId, Long commentId, Long userId)
    {
        ContentComment comment = requireNormalComment(feedId, commentId);
        if (!userId.equals(comment.getUserId()))
        {
            throw new ServiceException("无权删除该评论");
        }
        int hiddenCount = comment.getParentCommentId() == ROOT_COMMENT_ID
                ? commentMapper.hideNormalByFeedRootCommentId(feedId, commentId)
                : commentMapper.hideNormalById(commentId);
        if (hiddenCount > 0)
        {
            feedMapper.decreaseCommentCount(feedId, hiddenCount);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void likeComment(Long feedId, Long commentId, Long userId)
    {
        requirePublicFeed(feedId);
        ContentComment comment = requireNormalComment(feedId, commentId);
        if (interactionMapper.insertIgnore(userId, ContentTargetType.COMMENT.getValue(), commentId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            commentMapper.increaseLikeCount(commentId);
            if (!userId.equals(comment.getUserId()))
            {
                notificationService.create(comment.getUserId(), "FEED_COMMENT_LIKE", "评论收获了一个赞", "你的评论收到了新的点赞",
                        "COMMENT", commentId);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unlikeComment(Long feedId, Long commentId, Long userId)
    {
        requirePublicFeed(feedId);
        requireNormalComment(feedId, commentId);
        if (interactionMapper.deleteByUserAndTarget(userId, ContentTargetType.COMMENT.getValue(), commentId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            commentMapper.decreaseLikeCount(commentId);
        }
    }

    private FeedRecord requirePublicFeed(Long feedId)
    {
        FeedRecord feed = feedMapper.selectPublicById(feedId);
        if (feed == null)
        {
            throw new ServiceException("动态不存在或暂未公开");
        }
        return feed;
    }

    private ContentComment requireNormalComment(Long feedId, Long commentId)
    {
        ContentComment comment = commentMapper.selectNormalById(commentId, ContentTargetType.FEED.getValue(), feedId);
        if (comment == null)
        {
            throw new ServiceException("评论不存在或已删除");
        }
        return comment;
    }
}
