package com.ruoyi.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.RecipeCategoryRequest;
import com.ruoyi.domain.entity.RecipeCategory;
import com.ruoyi.domain.vo.RecipeCategoryResponse;
import com.ruoyi.enums.common.CodeValue;
import com.ruoyi.enums.community.CategoryStatus;
import com.ruoyi.mapper.RecipeCategoryMapper;
import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.mapping.RecipeCategoryMapping;
import com.ruoyi.service.IRecipeCategoryService;
import com.ruoyi.service.ISearchIndexOutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RecipeCategoryServiceImpl implements IRecipeCategoryService
{
    private static final long ROOT_CATEGORY_ID = 0L;

    private final RecipeCategoryMapper categoryMapper;
    private final RecipeCategoryMapping categoryMapping;
    private final ISearchIndexOutboxService searchOutboxService;

    @Override
    public List<RecipeCategoryResponse> listEnabled()
    {
        return categoryMapper.selectEnabledList();
    }

    @Override
    public List<RecipeCategoryResponse> listAdmin()
    {
        return categoryMapper.selectAdminList();
    }

    @Override
    public RecipeCategoryResponse getAdmin(Long categoryId)
    {
        RecipeCategoryResponse category = categoryMapper.selectAdminById(categoryId);
        if (category == null)
        {
            throw new ServiceException("菜谱分类不存在");
        }
        return category;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long create(RecipeCategoryRequest request)
    {
        ensureCodeUnique(request.getCategoryCode(), null);
        RecipeCategory category = new RecipeCategory();
        category.setParentId(ROOT_CATEGORY_ID);
        applyRequest(category, request, true);
        try
        {
            categoryMapper.insert(category);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("分类编码已存在");
        }
        return category.getCategoryId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(Long categoryId, RecipeCategoryRequest request)
    {
        RecipeCategory category = requireCategory(categoryId);
        if (!category.getCategoryCode().equals(request.getCategoryCode()))
        {
            throw new ServiceException("分类编码创建后不可修改");
        }
        applyRequest(category, request, false);
        categoryMapper.updateById(category);
        searchOutboxService.enqueue(SearchAggregateType.CATEGORY, categoryId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(Long categoryId)
    {
        requireCategory(categoryId);
        try
        {
            if (categoryMapper.deleteIfUnreferenced(categoryId) > 0)
            {
                return;
            }
        }
        catch (DataIntegrityViolationException e)
        {
            throw new ServiceException("分类下仍有菜谱，不能删除，请先停用分类或处理关联菜谱");
        }
        if (categoryMapper.countReferencedRecipes(categoryId) > 0)
        {
            throw new ServiceException("分类下仍有菜谱，不能删除，请先停用分类或处理关联菜谱");
        }
        throw new ServiceException("菜谱分类不存在或已删除");
    }

    @Override
    public void ensureEnabled(Long categoryId)
    {
        if (categoryId == null)
        {
            throw new ServiceException("请选择菜谱分类");
        }
        RecipeCategory category = requireCategory(categoryId);
        if (!CategoryStatus.ENABLED.getValue().equals(category.getStatus()))
        {
            throw new ServiceException("所选菜谱分类已停用");
        }
    }

    private RecipeCategory requireCategory(Long categoryId)
    {
        RecipeCategory category = categoryMapper.selectById(categoryId);
        if (category == null)
        {
            throw new ServiceException("菜谱分类不存在");
        }
        return category;
    }

    private void ensureCodeUnique(String categoryCode, Long categoryId)
    {
        LambdaQueryWrapper<RecipeCategory> query = new LambdaQueryWrapper<RecipeCategory>()
                .eq(RecipeCategory::getCategoryCode, categoryCode);
        if (categoryId != null)
        {
            query.ne(RecipeCategory::getCategoryId, categoryId);
        }
        if (categoryMapper.selectCount(query) > 0)
        {
            throw new ServiceException("分类编码已存在");
        }
    }

    private void applyRequest(RecipeCategory category, RecipeCategoryRequest request, boolean creating)
    {
        if (!CodeValue.contains(CategoryStatus.class, request.getStatus()))
        {
            throw new ServiceException("分类状态不合法");
        }
        if (creating)
        {
            category.setCategoryCode(request.getCategoryCode());
        }
        categoryMapping.updateEntity(request, category);
    }
}
