package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.ContentComment;
import com.ruoyi.domain.vo.FeedCommentResponse;
import com.ruoyi.domain.vo.RecipeCommentResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface ContentCommentMapper extends BaseMapper<ContentComment>
{
    ContentComment selectNormalById(@Param("commentId") Long commentId, @Param("targetType") String targetType,
            @Param("targetId") Long targetId);

    List<RecipeCommentResponse> selectRootComments(@Param("recipeId") Long recipeId, @Param("userId") Long userId);

    List<RecipeCommentResponse> selectReplies(@Param("recipeId") Long recipeId,
            @Param("parentCommentIds") Collection<Long> parentCommentIds, @Param("userId") Long userId);

    List<FeedCommentResponse> selectFeedRootComments(@Param("feedId") Long feedId, @Param("userId") Long userId);

    List<FeedCommentResponse> selectFeedReplies(@Param("feedId") Long feedId,
            @Param("parentCommentIds") Collection<Long> parentCommentIds, @Param("userId") Long userId);

    int hideNormalById(Long commentId);

    int hideNormalByRootCommentId(@Param("recipeId") Long recipeId, @Param("rootCommentId") Long rootCommentId);

    int hideNormalByFeedRootCommentId(@Param("feedId") Long feedId, @Param("rootCommentId") Long rootCommentId);

    int increaseLikeCount(Long commentId);

    int decreaseLikeCount(Long commentId);
}
