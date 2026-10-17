package com.ruoyi.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.domain.dto.RecipeIngredientRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.domain.dto.RecipeStepRequest;
import com.ruoyi.domain.entity.Recipe;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.domain.vo.RecipeResponse;
import com.ruoyi.domain.vo.RecipeReviewSummaryResponse;
import com.ruoyi.domain.vo.RecipeShareResponse;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.domain.vo.RecipeSearchIdPage;
import com.ruoyi.domain.vo.RecipeSearchPage;
import com.ruoyi.enums.common.CodeValue;
import com.ruoyi.enums.community.ContentActionType;
import com.ruoyi.enums.community.ContentTargetType;
import com.ruoyi.enums.recipe.RecipeAuditStatus;
import com.ruoyi.enums.recipe.RecipeDeleteFlag;
import com.ruoyi.enums.recipe.RecipeDifficulty;
import com.ruoyi.enums.recipe.RecipePublishStatus;
import com.ruoyi.enums.recommendation.BehaviorTargetType;
import com.ruoyi.enums.recommendation.BehaviorType;
import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.mapper.ContentInteractionMapper;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.mapping.RecipeMapping;
import com.ruoyi.service.INotificationService;
import com.ruoyi.service.IRecommendationService;
import com.ruoyi.service.IRecipeCategoryService;
import com.ruoyi.service.IRecipeService;
import com.ruoyi.service.IRecipeSearchEngine;
import com.ruoyi.service.ISearchIndexOutboxService;
import com.ruoyi.framework.config.ServerConfig;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class RecipeServiceImpl implements IRecipeService
{

    private final RecipeMapper recipeMapper;
    private final ContentInteractionMapper interactionMapper;
    private final IRecipeCategoryService categoryService;
    private final ObjectMapper objectMapper;
    private final RecipeMapping recipeMapping;
    private final INotificationService notificationService;
    private final IRecommendationService recommendationService;
    private final IRecipeSearchEngine searchEngine;
    private final ISearchIndexOutboxService searchOutboxService;
    private final ServerConfig serverConfig;

    @Override
    public List<RecipeResponse> listPublic(Long userId, RecipeQuery query)
    {
        return toResponses(recipeMapper.selectPublicList(userId, query), userId);
    }

    @Override
    public RecipeSearchPage searchPublic(Long userId, RecipeQuery query, int pageNum, int pageSize)
    {
        if (pageNum < 1 || pageSize < 1 || pageSize > 50)
        {
            throw new ServiceException("分页参数不合法，单页最多50条");
        }
        query.setKeyword(query.getKeyword().trim());
        if (searchEngine.isAvailable())
        {
            try
            {
                RecipeSearchIdPage idPage = searchEngine.search(userId, query, pageNum, pageSize);
                if (idPage.getRecipeIds().isEmpty())
                {
                    return new RecipeSearchPage(Collections.emptyList(), idPage.getTotal(), false);
                }
                List<RecipeResponse> responses = toResponses(
                        recipeMapper.selectPublicByIds(userId, idPage.getRecipeIds()), userId);
                java.util.Map<Long, RecipeResponse> byId = new java.util.HashMap<>();
                for (RecipeResponse response : responses)
                {
                    byId.put(response.getRecipeId(), response);
                }
                List<RecipeResponse> ordered = new java.util.ArrayList<>();
                for (Long recipeId : idPage.getRecipeIds())
                {
                    RecipeResponse response = byId.get(recipeId);
                    if (response != null)
                    {
                        ordered.add(response);
                    }
                }
                return new RecipeSearchPage(ordered, idPage.getTotal(), false);
            }
            catch (RuntimeException exception)
            {
                log.warn("Elasticsearch搜索失败，已降级为MySQL查询: {}", exception.getMessage());
            }
        }
        PageHelper.startPage(pageNum, pageSize);
        List<RecipeRecord> records = recipeMapper.selectPublicList(userId, query);
        long total = new PageInfo<>(records).getTotal();
        return new RecipeSearchPage(toResponses(records, userId), total, true);
    }

    @Override
    public RecommendationPage<RecipeResponse> listRecommended(Long userId, RecipeQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor)
    {
        RecommendationPage<Long> page = recommendationService.recommendRecipeIds(userId, query, pageNum, pageSize,
                recommendationRequestId, cursor);
        if (page.getRows().isEmpty())
        {
            return new RecommendationPage<>(Collections.emptyList(), page.getTotal(), page.getRecommendationRequestId(),
                    page.getNextCursor(), page.isHasMore());
        }
        List<RecipeResponse> responses = toResponses(recipeMapper.selectPublicByIds(userId, page.getRows()), userId);
        java.util.Map<Long, RecipeResponse> responseById = new java.util.HashMap<>();
        for (RecipeResponse response : responses) responseById.put(response.getRecipeId(), response);
        List<RecipeResponse> ordered = new java.util.ArrayList<>();
        for (Long recipeId : page.getRows())
        {
            RecipeResponse response = responseById.get(recipeId);
            if (response != null) ordered.add(response);
        }
        return new RecommendationPage<>(ordered, page.getTotal(), page.getRecommendationRequestId(),
                page.getNextCursor(), page.isHasMore());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public RecipeResponse getPublic(Long userId, Long recipeId)
    {
        RecipeRecord recipe = recipeMapper.selectPublicById(recipeId);
        if (recipe == null)
        {
            throw new ServiceException("菜谱不存在或暂未公开");
        }
        recipeMapper.increaseViewCount(recipeId);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        recipe.setViewCount(recipe.getViewCount() + 1);
        recommendationService.recordContentAction(userId, BehaviorTargetType.RECIPE, recipeId, BehaviorType.VIEW);
        return toResponses(Collections.singletonList(recipe), userId).get(0);
    }

    @Override
    public RecipeShareResponse getShareInfo(Long recipeId)
    {
        RecipeRecord recipe = requirePublic(recipeId);
        return recipeMapping.toShareResponse(recipe);
    }

    @Override
    public List<RecipeResponse> listFavorites(Long userId, RecipeQuery query)
    {
        return toResponses(recipeMapper.selectFavoritePublicList(userId, query), userId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void like(Long recipeId, Long userId)
    {
        RecipeRecord recipe = requirePublic(recipeId);
        if (interactionMapper.insertIgnore(userId, ContentTargetType.RECIPE.getValue(), recipeId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            recipeMapper.increaseLikeCount(recipeId);
            searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
            recommendationService.recordContentAction(userId, BehaviorTargetType.RECIPE, recipeId, BehaviorType.LIKE);
            if (!userId.equals(recipe.getAuthorId()))
            {
                notificationService.create(recipe.getAuthorId(), "RECIPE_LIKE", "菜谱收获了一个赞",
                        "你的菜谱《" + recipe.getTitle() + "》收到了新的点赞", "RECIPE", recipeId);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unlike(Long recipeId, Long userId)
    {
        requirePublic(recipeId);
        if (interactionMapper.deleteByUserAndTarget(userId, ContentTargetType.RECIPE.getValue(), recipeId,
                ContentActionType.LIKE.getValue()) > 0)
        {
            recipeMapper.decreaseLikeCount(recipeId);
            searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void favorite(Long recipeId, Long userId)
    {
        requirePublic(recipeId);
        if (interactionMapper.insertIgnore(userId, ContentTargetType.RECIPE.getValue(), recipeId,
                ContentActionType.FAVORITE.getValue()) > 0)
        {
            recipeMapper.increaseFavoriteCount(recipeId);
            searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
            recommendationService.recordContentAction(userId, BehaviorTargetType.RECIPE, recipeId, BehaviorType.FAVORITE);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unfavorite(Long recipeId, Long userId)
    {
        requirePublic(recipeId);
        if (interactionMapper.deleteByUserAndTarget(userId, ContentTargetType.RECIPE.getValue(), recipeId,
                ContentActionType.FAVORITE.getValue()) > 0)
        {
            recipeMapper.decreaseFavoriteCount(recipeId);
            searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        }
    }

    @Override
    public List<RecipeResponse> listMine(Long authorId, RecipeQuery query)
    {
        return toResponses(recipeMapper.selectOwnerList(authorId, query), authorId);
    }

    @Override
    public RecipeResponse getMine(Long recipeId, Long authorId)
    {
        RecipeRecord recipe = recipeMapper.selectOwnerById(recipeId, authorId);
        if (recipe == null)
        {
            throw new ServiceException("菜谱不存在或无权访问");
        }
        return toResponses(Collections.singletonList(recipe), authorId).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long createDraft(Long authorId, RecipeSaveRequest request)
    {
        Recipe recipe = new Recipe();
        recipe.setAuthorId(authorId);
        recipe.setAuditStatus(RecipeAuditStatus.DRAFT.getValue());
        recipe.setPublishStatus(RecipePublishStatus.OFF.getValue());
        recipe.setDelFlag(RecipeDeleteFlag.NORMAL.getValue());
        recipe.setDifficulty(RecipeDifficulty.MEDIUM.getValue());
        recipe.setCookMinutes(0);
        recipe.setLikeCount(0);
        recipe.setFavoriteCount(0);
        recipe.setCommentCount(0);
        recipe.setViewCount(0);
        applySaveRequest(recipe, request);
        recipeMapper.insert(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipe.getRecipeId());
        return recipe.getRecipeId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateDraft(Long recipeId, Long authorId, RecipeSaveRequest request)
    {
        Recipe recipe = requireOwned(recipeId, authorId);
        if (!RecipeAuditStatus.DRAFT.matches(recipe.getAuditStatus())
                && !RecipeAuditStatus.REJECTED.matches(recipe.getAuditStatus()))
        {
            throw new ServiceException("仅草稿或已驳回菜谱可以编辑");
        }
        applySaveRequest(recipe, request);
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void submit(Long recipeId, Long authorId)
    {
        Recipe recipe = requireOwned(recipeId, authorId);
        if (!RecipeAuditStatus.DRAFT.matches(recipe.getAuditStatus())
                && !RecipeAuditStatus.REJECTED.matches(recipe.getAuditStatus()))
        {
            throw new ServiceException("当前菜谱不能提交审核");
        }
        validateForPublish(recipe);
        recipe.setAuditStatus(RecipeAuditStatus.PENDING.getValue());
        recipe.setPublishStatus(RecipePublishStatus.OFF.getValue());
        recipe.setAuditBy(null);
        recipe.setAuditTime(null);
        recipe.setRejectReason(null);
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteMine(Long recipeId, Long authorId)
    {
        Recipe recipe = requireOwned(recipeId, authorId);
        recipe.setDelFlag(RecipeDeleteFlag.DELETED.getValue());
        recipe.setPublishStatus(RecipePublishStatus.OFF.getValue());
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
    }

    @Override
    public List<RecipeResponse> listAdmin(RecipeQuery query)
    {
        return toResponses(recipeMapper.selectAdminList(query), null);
    }

    @Override
    public List<RecipeResponse> listReview(RecipeQuery query)
    {
        return toResponses(recipeMapper.selectReviewList(query), null);
    }

    @Override
    public RecipeResponse getAdmin(Long recipeId)
    {
        RecipeRecord recipe = recipeMapper.selectAdminById(recipeId);
        if (recipe == null)
        {
            throw new ServiceException("菜谱不存在");
        }
        return toResponse(recipe);
    }

    @Override
    public RecipeReviewSummaryResponse getReviewSummary()
    {
        RecipeReviewSummaryResponse summary = recipeMapper.selectReviewSummary();
        return summary == null ? new RecipeReviewSummaryResponse() : summary;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Long createAdmin(Long operatorId, RecipeSaveRequest request)
    {
        Recipe recipe = new Recipe();
        recipe.setAuthorId(operatorId);
        recipe.setAuditStatus(RecipeAuditStatus.APPROVED.getValue());
        recipe.setAuditBy(operatorId);
        recipe.setAuditTime(LocalDateTime.now());
        recipe.setDelFlag(RecipeDeleteFlag.NORMAL.getValue());
        recipe.setLikeCount(0);
        recipe.setFavoriteCount(0);
        recipe.setCommentCount(0);
        recipe.setViewCount(0);
        applySaveRequest(recipe, request);
        validateForPublish(recipe);
        recipe.setPublishStatus(parsePublishStatus(request.getPublishStatus()));
        if (RecipePublishStatus.ON.matches(recipe.getPublishStatus()))
        {
            recipe.setPublishedTime(LocalDateTime.now());
        }
        recipeMapper.insert(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipe.getRecipeId());
        return recipe.getRecipeId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateAdmin(Long recipeId, RecipeSaveRequest request)
    {
        Recipe recipe = requireAdmin(recipeId);
        applySaveRequest(recipe, request);
        validateForPublish(recipe);
        if (StringUtils.isNotBlank(request.getPublishStatus()))
        {
            setPublishStatus(recipe, parsePublishStatus(request.getPublishStatus()));
        }
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void changePublishStatus(Long recipeId, String publishStatus)
    {
        Recipe recipe = requireAdmin(recipeId);
        if (!RecipeAuditStatus.APPROVED.matches(recipe.getAuditStatus()))
        {
            throw new ServiceException("仅审核通过的菜谱可上下架");
        }
        setPublishStatus(recipe, parsePublishStatus(publishStatus));
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void approve(Long recipeId, Long operatorId)
    {
        Recipe recipe = requireAdmin(recipeId);
        requirePending(recipe);
        recipe.setAuditStatus(RecipeAuditStatus.APPROVED.getValue());
        recipe.setAuditBy(operatorId);
        recipe.setAuditTime(LocalDateTime.now());
        recipe.setRejectReason(null);
        setPublishStatus(recipe, RecipePublishStatus.ON.getValue());
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        notificationService.create(recipe.getAuthorId(), "RECIPE_AUDIT", "菜谱审核已通过",
                "你的菜谱《" + recipe.getTitle() + "》已通过审核", "RECIPE", recipeId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void reject(Long recipeId, Long operatorId, String reason)
    {
        if (StringUtils.isBlank(reason) || reason.length() > 500)
        {
            throw new ServiceException("驳回原因不能为空且不能超过500个字符");
        }
        Recipe recipe = requireAdmin(recipeId);
        requirePending(recipe);
        recipe.setAuditStatus(RecipeAuditStatus.REJECTED.getValue());
        recipe.setPublishStatus(RecipePublishStatus.OFF.getValue());
        recipe.setAuditBy(operatorId);
        recipe.setAuditTime(LocalDateTime.now());
        recipe.setRejectReason(reason.trim());
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
        notificationService.create(recipe.getAuthorId(), "RECIPE_AUDIT", "菜谱审核未通过",
                "你的菜谱《" + recipe.getTitle() + "》未通过审核：" + reason.trim(), "RECIPE", recipeId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteAdmin(Long recipeId)
    {
        Recipe recipe = requireAdmin(recipeId);
        recipe.setDelFlag(RecipeDeleteFlag.DELETED.getValue());
        recipe.setPublishStatus(RecipePublishStatus.OFF.getValue());
        recipeMapper.updateById(recipe);
        searchOutboxService.enqueue(SearchAggregateType.RECIPE, recipeId);
    }

    private Recipe requireOwned(Long recipeId, Long authorId)
    {
        Recipe recipe = recipeMapper.selectById(recipeId);
        if (recipe == null || !RecipeDeleteFlag.NORMAL.matches(recipe.getDelFlag()) || !authorId.equals(recipe.getAuthorId()))
        {
            throw new ServiceException("菜谱不存在或无权操作");
        }
        return recipe;
    }

    private RecipeRecord requirePublic(Long recipeId)
    {
        RecipeRecord recipe = recipeMapper.selectPublicById(recipeId);
        if (recipe == null)
        {
            throw new ServiceException("菜谱不存在或暂未公开");
        }
        return recipe;
    }

    private Recipe requireAdmin(Long recipeId)
    {
        Recipe recipe = recipeMapper.selectById(recipeId);
        if (recipe == null || !RecipeDeleteFlag.NORMAL.matches(recipe.getDelFlag()))
        {
            throw new ServiceException("菜谱不存在");
        }
        return recipe;
    }

    private void requirePending(Recipe recipe)
    {
        if (!RecipeAuditStatus.PENDING.matches(recipe.getAuditStatus()))
        {
            throw new ServiceException("仅待审核菜谱可以执行该操作");
        }
    }

    private void applySaveRequest(Recipe recipe, RecipeSaveRequest request)
    {
        if (request.getCategoryId() != null)
        {
            categoryService.ensureEnabled(request.getCategoryId());
            recipe.setCategoryId(request.getCategoryId());
        }
        recipeMapping.updateRecipe(request, recipe);
        if (request.getTitle() != null) recipe.setTitle(trimToNull(request.getTitle()));
        if (request.getCoverUrl() != null) recipe.setCoverUrl(trimToNull(request.getCoverUrl()));
        if (request.getSummary() != null) recipe.setSummary(trimToNull(request.getSummary()));
        if (request.getIngredients() != null) recipe.setIngredientsJson(writeJson(request.getIngredients()));
        if (request.getSteps() != null) recipe.setStepsJson(writeJson(request.getSteps()));
        if (request.getTags() != null) recipe.setTagsJson(writeJson(request.getTags()));
        if (request.getTips() != null) recipe.setTips(trimToNull(request.getTips()));
    }

    private void validateForPublish(Recipe recipe)
    {
        if (StringUtils.isBlank(recipe.getTitle()) || StringUtils.isBlank(recipe.getCoverUrl()))
        {
            throw new ServiceException("请完善菜谱标题和封面图");
        }
        categoryService.ensureEnabled(recipe.getCategoryId());
        if (!CodeValue.contains(RecipeDifficulty.class, recipe.getDifficulty()))
        {
            throw new ServiceException("菜谱难度不合法");
        }
        if (recipe.getCookMinutes() == null || recipe.getCookMinutes() <= 0)
        {
            throw new ServiceException("烹饪时间必须大于0分钟");
        }
        if (recipe.getServings() != null && recipe.getServings() <= 0)
        {
            throw new ServiceException("份量必须大于0");
        }
        List<RecipeIngredientRequest> ingredients = readIngredients(recipe.getIngredientsJson());
        if (ingredients.isEmpty() || ingredients.stream().anyMatch(item -> StringUtils.isBlank(item.getName()) || StringUtils.isBlank(item.getAmount())))
        {
            throw new ServiceException("请至少填写一项完整食材及用量");
        }
        List<RecipeStepRequest> steps = readSteps(recipe.getStepsJson());
        if (steps.size() < 2 || steps.stream().anyMatch(item -> StringUtils.isBlank(item.getContent())))
        {
            throw new ServiceException("请至少填写两条完整烹饪步骤");
        }
    }

    private void setPublishStatus(Recipe recipe, String publishStatus)
    {
        recipe.setPublishStatus(publishStatus);
        if (RecipePublishStatus.ON.matches(publishStatus) && recipe.getPublishedTime() == null)
        {
            recipe.setPublishedTime(LocalDateTime.now());
        }
    }

    private String parsePublishStatus(String value)
    {
        if (RecipePublishStatus.ON.matches(value) || RecipePublishStatus.OFF.matches(value))
        {
            return value;
        }
        throw new ServiceException("上架状态不合法");
    }

    private RecipeResponse toResponse(RecipeRecord record)
    {
        RecipeResponse response = recipeMapping.toResponse(record);
        response.setIngredients(readIngredients(record.getIngredientsJson()));
        response.setSteps(readSteps(record.getStepsJson()));
        response.setTags(readTags(record.getTagsJson()));
        response.setCoverUrl(toRequestUrl(response.getCoverUrl()));
        response.getSteps().forEach(step -> step.setImageUrl(toRequestUrl(step.getImageUrl())));
        return response;
    }

    private String toRequestUrl(String value)
    {
        if (StringUtils.isBlank(value))
        {
            return value;
        }
        try
        {
            java.net.URI uri = java.net.URI.create(value);
            if (uri.isAbsolute())
            {
                String path = uri.getPath();
                if (path == null || !path.startsWith(Constants.RESOURCE_PREFIX + "/"))
                {
                    return value;
                }
                return requestBaseUrl() + path;
            }
        }
        catch (IllegalArgumentException ignored)
        {
            return value;
        }
        return value;
    }

    private String requestBaseUrl()
    {
        try
        {
            return serverConfig.getUrl();
        }
        catch (IllegalStateException exception)
        {
            return "";
        }
    }

    private List<RecipeResponse> toResponses(List<RecipeRecord> records, Long userId)
    {
        List<RecipeResponse> responses = records.stream().map(this::toResponse).toList();
        if (!responses.isEmpty() && userId != null)
        {
            Set<Long> recipeIds = new HashSet<>();
            for (RecipeResponse response : responses)
            {
                recipeIds.add(response.getRecipeId());
            }
            Set<Long> likedRecipeIds = interactionMapper.selectTargetIds(userId, ContentTargetType.RECIPE.getValue(),
                    ContentActionType.LIKE.getValue(), recipeIds);
            Set<Long> favoritedRecipeIds = interactionMapper.selectTargetIds(userId, ContentTargetType.RECIPE.getValue(),
                    ContentActionType.FAVORITE.getValue(), recipeIds);
            for (RecipeResponse response : responses)
            {
                response.setLiked(likedRecipeIds.contains(response.getRecipeId()));
                response.setFavorited(favoritedRecipeIds.contains(response.getRecipeId()));
            }
        }
        return preservePage(records, responses);
    }

    /** 保留 PageHelper 查询的总数，避免 DTO 转换后总数退化为当前页记录数。 */
    private List<RecipeResponse> preservePage(List<RecipeRecord> records, List<RecipeResponse> responses)
    {
        if (!(records instanceof Page<?> sourcePage))
        {
            return responses;
        }
        Page<RecipeResponse> responsePage = new Page<>(sourcePage.getPageNum(), sourcePage.getPageSize(), sourcePage.isCount());
        responsePage.setTotal(sourcePage.getTotal());
        responsePage.addAll(responses);
        return responsePage;
    }

    private List<RecipeIngredientRequest> readIngredients(String json)
    {
        return readJson(json, new TypeReference<>() {
        });
    }

    private List<RecipeStepRequest> readSteps(String json)
    {
        return readJson(json, new TypeReference<>() {
        });
    }

    private List<String> readTags(String json)
    {
        return readJson(json, new TypeReference<>() {
        });
    }

    private <T> List<T> readJson(String json, TypeReference<List<T>> type)
    {
        if (StringUtils.isBlank(json))
        {
            return Collections.emptyList();
        }
        try
        {
            return objectMapper.readValue(json, type);
        }
        catch (JsonProcessingException e)
        {
            throw new ServiceException("菜谱内容数据格式异常");
        }
    }

    private String writeJson(Object value)
    {
        try
        {
            return objectMapper.writeValueAsString(value);
        }
        catch (JsonProcessingException e)
        {
            throw new ServiceException("菜谱内容保存失败");
        }
    }

    private String trimToNull(String value)
    {
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
