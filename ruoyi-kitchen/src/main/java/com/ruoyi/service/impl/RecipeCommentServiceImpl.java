package com.ruoyi.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.RecipeCommentRequest;
import com.ruoyi.domain.entity.ContentComment;
import com.ruoyi.domain.vo.RecipeCommentResponse;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.enums.community.CommentStatus;
import com.ruoyi.enums.community.ContentActionType;
import com.ruoyi.enums.community.ContentTargetType;
import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.mapper.ContentCommentMapper;
import com.ruoyi.mapper.ContentInteractionMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.service.INotificationService;
import com.ruoyi.service.IRecipeCommentService;
import com.ruoyi.service.ISearchIndexOutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 菜谱评论、回复及评论点赞业务。 */
@Service
@RequiredArgsConstructor
public class RecipeCommentServiceImpl implements IRecipeCommentService
{
    private static final long ROOT_COMMENT_ID = 0L;

    private final RecipeMapper recipeMapper;
    private final ContentCommentMapper commentMapper;
    private final ContentInteractionMapper interactionMapper;
    private final INotificationService notificationService;
    private final ISearchIndexOutboxService searchOutboxService;

    @Override
    public List<RecipeCommentResponse> listComments(Long recipeId, Long userId)
    {
        requirePublicRecipe(recipeId);
        List<RecipeCommentResponse> rootComments = commentMapper.selectRootComments(recipeId, userId);
        if (rootComments.isEmpty())
        {
            return rootComments;
        }
        List<Long> rootCommentIds = rootComments.stream().map(RecipeCommentResponse::getCommentId).toList();
        Map<Long, List<RecipeCommentResponse>> repliesByParentId = commentMapper
                .selectReplies(recipeId, rootCommentIds, userId)
                .stream()
                .collect(Collectors.groupingBy(RecipeCommentResponse::getParentCommentId));
        for (RecipeCommentResponse rootComment : rootComments)
        {
            rootComment.setReplies(repliesByParentId.getOrDefault(rootComment.getCommentId(), Collections.emptyList()));
        }
        return rootComments;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long createComment(Long recipeId, Long userId, RecipeCommentRequest request)
    {
        RecipeRecord recipe = requirePublicRecipe(recipeId);
        ContentComment comment = new ContentComment();
        comment.setTargetType(ContentTargetType.RECIPE.getValue());
        comment.setTargetId(recipeId);
        comment.setUserId(userId);
        comment.setParentCommentId(ROOT_COMMENT_ID);
        comment.setContent(request.getContent().trim());
        comment.setLikeCount(0);
        comment.setStatus(CommentStatus.NORMAL.getValue());
        if (request.getReplyCommentId() != null)
        {
            ContentComment repliedComment = requireNormalComment(recipeId, request.getReplyCommentId());
            comment.setParentCommentId(repliedComment.getParentCommentId() == ROOT_COMMENT_ID
                    ? repliedComment.getCommentId() : repliedComment.getParentCommentId());
            comment.setReplyUserId(repliedComment.getUserId());
        }
        commentMapper.insert(comment);
        recipeMapper.increaseCommentCount(recipeId);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        Long recipientId = comment.getReplyUserId() == null ? recipe.getAuthorId() : comment.getReplyUserId();
        if (!userId.equals(recipientId))
        {
            notificationService.create(recipientId, "RECIPE_COMMENT", "菜谱有了新评论", "你的菜谱收到了新的评论", "RECIPE", recipeId);
        }
        return comment.getCommentId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteComment(Long recipeId, Long commentId, Long userId)
    {
        ContentComment comment = requireNormalComment(recipeId, commentId);
        if (!userId.equals(comment.getUserId()))
        {
            throw new ServiceException("无权删除该评论");
        }
        int hiddenCount = comment.getParentCommentId() == ROOT_COMMENT_ID
                ? commentMapper.hideNormalByRootCommentId(recipeId, commentId)
                : commentMapper.hideNormalById(commentId);
        if (hiddenCount > 0)
        {
            recipeMapper.decreaseCommentCount(recipeId, hiddenCount);
            searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void likeComment(Long recipeId, Long commentId, Long userId)
    {
        requirePublicRecipe(recipeId);
        ContentComment comment = requireNormalComment(recipeId, commentId);
        if (interactionMapper.insertIgnore(userId, ContentTargetType.COMMENT.getValue(), commentId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            commentMapper.increaseLikeCount(commentId);
            if (!userId.equals(comment.getUserId()))
            {
                notificationService.create(comment.getUserId(), "RECIPE_COMMENT_LIKE", "评论收获了一个赞", "你的评论收到了新的点赞",
                        "COMMENT", commentId);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unlikeComment(Long recipeId, Long commentId, Long userId)
    {
        requirePublicRecipe(recipeId);
        requireNormalComment(recipeId, commentId);
        if (interactionMapper.deleteByUserAndTarget(userId, ContentTargetType.COMMENT.getValue(), commentId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            commentMapper.decreaseLikeCount(commentId);
        }
    }

    private RecipeRecord requirePublicRecipe(Long recipeId)
    {
        RecipeRecord recipe = recipeMapper.selectPublicById(recipeId);
        if (recipe == null)
        {
            throw new ServiceException("菜谱不存在或暂未公开");
        }
        return recipe;
    }

    private ContentComment requireNormalComment(Long recipeId, Long commentId)
    {
        ContentComment comment = commentMapper.selectNormalById(commentId, ContentTargetType.RECIPE.getValue(), recipeId);
        if (comment == null)
        {
            throw new ServiceException("评论不存在或已删除");
        }
        return comment;
    }
}
