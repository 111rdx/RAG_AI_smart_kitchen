package com.ruoyi.service;

import com.ruoyi.domain.dto.RecipeCommentRequest;
import com.ruoyi.domain.vo.RecipeCommentResponse;

import java.util.List;

/** 菜谱评论业务服务。 */
public interface IRecipeCommentService
{
    List<RecipeCommentResponse> listComments(Long recipeId, Long userId);

    Long createComment(Long recipeId, Long userId, RecipeCommentRequest request);

    void deleteComment(Long recipeId, Long commentId, Long userId);

    void likeComment(Long recipeId, Long commentId, Long userId);

    void unlikeComment(Long recipeId, Long commentId, Long userId);
}
