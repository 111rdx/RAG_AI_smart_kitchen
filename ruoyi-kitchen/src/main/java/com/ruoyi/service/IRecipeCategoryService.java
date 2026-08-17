package com.ruoyi.service;

import com.ruoyi.domain.dto.RecipeCategoryRequest;
import com.ruoyi.domain.vo.RecipeCategoryResponse;

import java.util.List;

/** 菜谱分类业务服务接口。 */
public interface IRecipeCategoryService
{
    List<RecipeCategoryResponse> listEnabled();

    List<RecipeCategoryResponse> listAdmin();

    RecipeCategoryResponse getAdmin(Long categoryId);

    Long create(RecipeCategoryRequest request);

    void update(Long categoryId, RecipeCategoryRequest request);

    void delete(Long categoryId);

    void ensureEnabled(Long categoryId);
}
