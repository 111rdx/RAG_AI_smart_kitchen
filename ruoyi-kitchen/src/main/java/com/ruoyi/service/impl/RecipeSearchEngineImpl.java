package com.ruoyi.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.mapping.DynamicMapping;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.indices.GetAliasResponse;
import co.elastic.clients.elasticsearch.indices.UpdateAliasesRequest;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.config.SearchProperties;
import com.ruoyi.config.SearchRabbitConfig;
import com.ruoyi.domain.dto.RecipeIngredientRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.vo.RecipeSearchDocument;
import com.ruoyi.domain.vo.RecipeSearchIdPage;
import com.ruoyi.domain.vo.RecipeSearchIndexRecord;
import com.ruoyi.domain.vo.SearchIndexStatusResponse;
import com.ruoyi.enums.recipe.RecipeAuditStatus;
import com.ruoyi.enums.recipe.RecipeDeleteFlag;
import com.ruoyi.enums.recipe.RecipePublishStatus;
import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.mapper.RecipeMapper;
import com.ruoyi.mapper.SearchIndexOutboxMapper;
import com.ruoyi.service.IRecipeSearchEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecipeSearchEngineImpl implements IRecipeSearchEngine
{
    private static final String ENABLED_STATUS = "0";

    private final ObjectProvider<ElasticsearchClient> clientProvider;
    private final RecipeMapper recipeMapper;
    private final SearchIndexOutboxMapper outboxMapper;
    private final SearchProperties properties;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<RabbitAdmin> rabbitAdminProvider;
    private final ReentrantReadWriteLock rebuildLock = new ReentrantReadWriteLock();
    private volatile String lastError;

    @Override
    public RecipeSearchIdPage search(Long userId, RecipeQuery recipeQuery, int pageNum, int pageSize)
    {
        ElasticsearchClient client = requireClient();
        String keyword = recipeQuery.getKeyword();
        int normalizedSize = Math.min(pageSize, properties.getElasticsearch().getMaxPageSize());
        int from = Math.multiplyExact(pageNum - 1, normalizedSize);
        if (from + normalizedSize > 10_000)
        {
            throw new IllegalArgumentException("搜索结果最多支持浏览10000条");
        }

        List<Query> should = new ArrayList<>();
        should.add(Query.of(q -> q.term(t -> t.field("title.keyword").value(keyword).boost(12.0f))));
        should.add(Query.of(q -> q.matchPhrase(m -> m.field("title").query(keyword).boost(8.0f))));
        should.add(Query.of(q -> q.multiMatch(m -> m.query(keyword)
                .fields("title^6", "ingredientNames^4", "authorName^3", "summary^2", "tags^2", "categoryName^1.5")
                .minimumShouldMatch("60%"))));

        List<Query> excluded = new ArrayList<>();
        addTermsExclusion(excluded, "authorId", recipeMapper.selectBlockedAuthorIds(userId));
        addTermsExclusion(excluded, "recipeId", recipeMapper.selectReportedRecipeIds(userId));
        List<Query> filters = new ArrayList<>();
        if (recipeQuery.getCategoryId() != null)
        {
            filters.add(Query.of(q -> q.term(t -> t.field("categoryId").value(recipeQuery.getCategoryId()))));
        }
        if (recipeQuery.getDifficulty() != null && !recipeQuery.getDifficulty().isBlank())
        {
            filters.add(Query.of(q -> q.term(t -> t.field("difficulty").value(recipeQuery.getDifficulty()))));
        }
        if ((recipeQuery.getAuditStatus() != null && !RecipeAuditStatus.APPROVED.matches(recipeQuery.getAuditStatus()))
                || (recipeQuery.getPublishStatus() != null
                && !RecipePublishStatus.ON.matches(recipeQuery.getPublishStatus())))
        {
            filters.add(Query.of(q -> q.matchNone(matchNone -> matchNone)));
        }
        Query query = Query.of(q -> q.bool(b -> b.should(should).minimumShouldMatch("1")
                .filter(filters).mustNot(excluded)));
        try
        {
            SearchResponse<RecipeSearchDocument> response = client.search(s -> s
                            .index(properties.getElasticsearch().getIndexAlias())
                            .from(from)
                            .size(normalizedSize)
                            .trackTotalHits(t -> t.enabled(true))
                            .query(query)
                            .sort(sort -> sort.score(score -> score.order(SortOrder.Desc)))
                            .sort(sort -> sort.field(field -> field.field("favoriteCount").order(SortOrder.Desc)))
                            .sort(sort -> sort.field(field -> field.field("likeCount").order(SortOrder.Desc)))
                            .sort(sort -> sort.field(field -> field.field("publishedTime").order(SortOrder.Desc))),
                    RecipeSearchDocument.class);
            List<Long> ids = response.hits().hits().stream().map(hit -> Long.valueOf(hit.id())).toList();
            long total = response.hits().total() == null ? ids.size() : response.hits().total().value();
            lastError = null;
            return new RecipeSearchIdPage(ids, total);
        }
        catch (Exception e)
        {
            lastError = summarize(e);
            throw new IllegalStateException("Elasticsearch查询失败", e);
        }
    }

    @Override
    public void synchronize(SearchAggregateType aggregateType, Long aggregateId)
    {
        rebuildLock.readLock().lock();
        try
        {
            if (aggregateType == SearchAggregateType.RECIPE)
            {
                synchronizeRecipe(aggregateId);
                return;
            }
            synchronizeRelatedRecipes(aggregateType, aggregateId);
        }
        finally
        {
            rebuildLock.readLock().unlock();
        }
    }

    private void synchronizeRelatedRecipes(SearchAggregateType aggregateType, Long aggregateId)
    {
        long afterId = 0L;
        int batchSize = properties.getElasticsearch().getBulkSize();
        while (true)
        {
            List<Long> recipeIds = aggregateType == SearchAggregateType.AUTHOR
                    ? recipeMapper.selectIdsByAuthorId(aggregateId, afterId, batchSize)
                    : recipeMapper.selectIdsByCategoryId(aggregateId, afterId, batchSize);
            if (recipeIds.isEmpty())
            {
                return;
            }
            for (Long recipeId : recipeIds)
            {
                synchronizeRecipe(recipeId);
            }
            afterId = recipeIds.get(recipeIds.size() - 1);
            if (recipeIds.size() < batchSize)
            {
                return;
            }
        }
    }

    @Override
    public synchronized long rebuild()
    {
        rebuildLock.writeLock().lock();
        try
        {
            ElasticsearchClient client = requireClient();
            String alias = properties.getElasticsearch().getIndexAlias();
            String versionIndex = alias + "_" + properties.getElasticsearch().getIndexVersion();
            String newIndex = client.indices().exists(exists -> exists.index(versionIndex)).value()
                    ? versionIndex + "_" + System.currentTimeMillis() : versionIndex;
            createIndex(client, newIndex);
            long count = bulkLoad(client, newIndex);
            Set<String> oldIndices = aliasIndices(client, alias);
            UpdateAliasesRequest.Builder aliases = new UpdateAliasesRequest.Builder();
            for (String oldIndex : oldIndices)
            {
                aliases.actions(action -> action.remove(remove -> remove.index(oldIndex).alias(alias)));
            }
            aliases.actions(action -> action.add(add -> add.index(newIndex).alias(alias).isWriteIndex(true)));
            client.indices().updateAliases(aliases.build());
            for (String oldIndex : oldIndices)
            {
                if (!oldIndex.equals(newIndex))
                {
                    client.indices().delete(delete -> delete.index(oldIndex));
                }
            }
            lastError = null;
            log.info("菜谱搜索索引重建完成，索引={}，文档数={}", newIndex, count);
            return count;
        }
        catch (Exception e)
        {
            lastError = summarize(e);
            throw new IllegalStateException("Elasticsearch索引重建失败", e);
        }
        finally
        {
            rebuildLock.writeLock().unlock();
        }
    }

    @Override
    public SearchIndexStatusResponse status()
    {
        SearchIndexStatusResponse status = new SearchIndexStatusResponse();
        status.setEnabled(properties.getElasticsearch().isEnabled());
        status.setIndexAlias(properties.getElasticsearch().getIndexAlias());
        status.setOutboxPending(outboxMapper.countPending());
        status.setLastError(lastError);
        ElasticsearchClient client = clientProvider.getIfAvailable();
        if (client != null)
        {
            try
            {
                status.setAvailable(client.ping().value());
                if (status.isAvailable() && !aliasIndices(client, status.getIndexAlias()).isEmpty())
                {
                    status.setDocumentCount(client.count(c -> c.index(status.getIndexAlias())).count());
                }
            }
            catch (Exception e)
            {
                status.setAvailable(false);
                status.setLastError(summarize(e));
            }
        }
        RabbitAdmin rabbitAdmin = rabbitAdminProvider.getIfAvailable();
        if (rabbitAdmin != null)
        {
            try
            {
                QueueInformation main = rabbitAdmin.getQueueInfo(SearchRabbitConfig.QUEUE);
                QueueInformation dead = rabbitAdmin.getQueueInfo(SearchRabbitConfig.DEAD_QUEUE);
                status.setQueueMessages(main == null ? null : main.getMessageCount());
                status.setDeadLetterMessages(dead == null ? null : dead.getMessageCount());
            }
            catch (Exception e)
            {
                status.setLastError(summarize(e));
            }
        }
        return status;
    }

    @Override
    public boolean isAvailable()
    {
        ElasticsearchClient client = clientProvider.getIfAvailable();
        if (!properties.getElasticsearch().isEnabled() || client == null)
        {
            return false;
        }
        try
        {
            return client.ping().value() && !aliasIndices(client, properties.getElasticsearch().getIndexAlias()).isEmpty();
        }
        catch (Exception e)
        {
            lastError = summarize(e);
            return false;
        }
    }

    @Override
    public void deleteRecipes(Collection<Long> recipeIds)
    {
        if (recipeIds == null)
        {
            return;
        }
        rebuildLock.readLock().lock();
        try
        {
            for (Long recipeId : recipeIds)
            {
                deleteRecipe(requireClient(), recipeId);
            }
        }
        finally
        {
            rebuildLock.readLock().unlock();
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initializeIndex()
    {
        if (!properties.getElasticsearch().isEnabled())
        {
            return;
        }
        try
        {
            ElasticsearchClient client = requireClient();
            String alias = properties.getElasticsearch().getIndexAlias();
            String expectedVersion = alias + "_" + properties.getElasticsearch().getIndexVersion();
            Set<String> currentIndices = aliasIndices(client, alias);
            boolean currentMappingVersion = currentIndices.stream()
                    .anyMatch(index -> index.equals(expectedVersion) || index.startsWith(expectedVersion + "_"));
            if (client.ping().value() && (currentIndices.isEmpty() || !currentMappingVersion))
            {
                rebuild();
            }
        }
        catch (Exception e)
        {
            lastError = summarize(e);
            log.warn("Elasticsearch暂不可用，关键词搜索将降级为MySQL: {}", lastError);
        }
    }

    private void synchronizeRecipe(Long recipeId)
    {
        ElasticsearchClient client = requireClient();
        RecipeSearchIndexRecord record = recipeMapper.selectSearchIndexById(recipeId);
        if (!isSearchable(record))
        {
            deleteRecipe(client, recipeId);
            return;
        }
        try
        {
            client.index(index -> index.index(properties.getElasticsearch().getIndexAlias())
                    .id(String.valueOf(recipeId)).document(toDocument(record)));
            lastError = null;
        }
        catch (Exception e)
        {
            lastError = summarize(e);
            throw new IllegalStateException("Elasticsearch索引写入失败", e);
        }
    }

    private void deleteRecipe(ElasticsearchClient client, Long recipeId)
    {
        try
        {
            client.delete(delete -> delete.index(properties.getElasticsearch().getIndexAlias())
                    .id(String.valueOf(recipeId)));
            lastError = null;
        }
        catch (Exception e)
        {
            lastError = summarize(e);
            throw new IllegalStateException("Elasticsearch索引删除失败", e);
        }
    }

    private long bulkLoad(ElasticsearchClient client, String indexName) throws IOException
    {
        long total = 0;
        long afterId = 0;
        int batchSize = properties.getElasticsearch().getBulkSize();
        while (true)
        {
            List<RecipeSearchIndexRecord> records = recipeMapper.selectSearchableIndexBatch(afterId, batchSize);
            if (records.isEmpty())
            {
                return total;
            }
            BulkRequest.Builder request = new BulkRequest.Builder();
            for (RecipeSearchIndexRecord record : records)
            {
                request.operations(operation -> operation.index(index -> index.index(indexName)
                        .id(String.valueOf(record.getRecipeId())).document(toDocument(record))));
            }
            BulkResponse response = client.bulk(request.build());
            if (response.errors())
            {
                throw new IllegalStateException("Elasticsearch批量写入包含失败项");
            }
            total += records.size();
            afterId = records.get(records.size() - 1).getRecipeId();
        }
    }

    private void createIndex(ElasticsearchClient client, String indexName) throws IOException
    {
        client.indices().create(create -> create.index(indexName)
                .settings(settings -> settings.numberOfShards("1").numberOfReplicas("0"))
                .mappings(mapping -> mapping.dynamic(DynamicMapping.Strict)
                        .properties("recipeId", property -> property.long_(value -> value))
                        .properties("authorId", property -> property.long_(value -> value))
                        .properties("authorName", property -> property.text(value -> value.analyzer("smartcn")))
                        .properties("categoryId", property -> property.long_(value -> value))
                        .properties("categoryName", property -> property.text(value -> value.analyzer("smartcn")))
                        .properties("title", property -> property.text(value -> value.analyzer("smartcn")
                                .searchAnalyzer("smartcn")
                                .fields("keyword", field -> field.keyword(keyword -> keyword.ignoreAbove(256)))))
                        .properties("summary", property -> property.text(value -> value.analyzer("smartcn")))
                        .properties("ingredientNames", property -> property.text(value -> value.analyzer("smartcn")))
                        .properties("tags", property -> property.text(value -> value.analyzer("smartcn")))
                        .properties("difficulty", property -> property.keyword(value -> value))
                        .properties("likeCount", property -> property.integer(value -> value))
                        .properties("favoriteCount", property -> property.integer(value -> value))
                        .properties("commentCount", property -> property.integer(value -> value))
                        .properties("viewCount", property -> property.integer(value -> value))
                        .properties("publishedTime", property -> property.date(value -> value.format("epoch_millis")))));
    }

    private Set<String> aliasIndices(ElasticsearchClient client, String alias) throws IOException
    {
        if (!client.indices().existsAlias(exists -> exists.name(alias)).value())
        {
            return Collections.emptySet();
        }
        GetAliasResponse response = client.indices().getAlias(get -> get.name(alias));
        return response.result().keySet();
    }

    private RecipeSearchDocument toDocument(RecipeSearchIndexRecord record)
    {
        RecipeSearchDocument document = new RecipeSearchDocument();
        document.setRecipeId(record.getRecipeId());
        document.setAuthorId(record.getAuthorId());
        document.setAuthorName(record.getAuthorName());
        document.setCategoryId(record.getCategoryId());
        document.setCategoryName(record.getCategoryName());
        document.setTitle(record.getTitle());
        document.setSummary(record.getSummary());
        document.setIngredientNames(readIngredients(record.getIngredientsJson()).stream()
                .map(RecipeIngredientRequest::getName).filter(name -> name != null && !name.isBlank()).toList());
        document.setTags(readStrings(record.getTagsJson()));
        document.setDifficulty(record.getDifficulty());
        document.setLikeCount(defaultZero(record.getLikeCount()));
        document.setFavoriteCount(defaultZero(record.getFavoriteCount()));
        document.setCommentCount(defaultZero(record.getCommentCount()));
        document.setViewCount(defaultZero(record.getViewCount()));
        document.setPublishedTime(record.getPublishedTime() == null ? 0L
                : record.getPublishedTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        return document;
    }

    private boolean isSearchable(RecipeSearchIndexRecord record)
    {
        return record != null
                && RecipeDeleteFlag.NORMAL.matches(record.getDeleteFlag())
                && RecipeAuditStatus.APPROVED.matches(record.getAuditStatus())
                && RecipePublishStatus.ON.matches(record.getPublishStatus())
                && ENABLED_STATUS.equals(record.getCategoryStatus())
                && ENABLED_STATUS.equals(record.getAuthorStatus())
                && ENABLED_STATUS.equals(record.getAuthorDeleteFlag());
    }

    private List<RecipeIngredientRequest> readIngredients(String json)
    {
        return readJson(json, new TypeReference<>() { });
    }

    private List<String> readStrings(String json)
    {
        return readJson(json, new TypeReference<>() { });
    }

    private <T> List<T> readJson(String json, TypeReference<List<T>> type)
    {
        if (json == null || json.isBlank())
        {
            return Collections.emptyList();
        }
        try
        {
            return objectMapper.readValue(json, type);
        }
        catch (Exception e)
        {
            log.warn("菜谱搜索索引JSON字段解析失败", e);
            return Collections.emptyList();
        }
    }

    private void addTermsExclusion(List<Query> exclusions, String field, List<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return;
        }
        List<FieldValue> values = ids.stream().distinct().map(FieldValue::of).toList();
        exclusions.add(Query.of(q -> q.terms(t -> t.field(field).terms(v -> v.value(values)))));
    }

    private ElasticsearchClient requireClient()
    {
        ElasticsearchClient client = clientProvider.getIfAvailable();
        if (!properties.getElasticsearch().isEnabled() || client == null)
        {
            throw new IllegalStateException("Elasticsearch未启用");
        }
        return client;
    }

    private int defaultZero(Integer value)
    {
        return value == null ? 0 : value;
    }

    private String summarize(Throwable throwable)
    {
        String message = throwable.getMessage();
        if (message == null || message.isBlank())
        {
            message = throwable.getClass().getSimpleName();
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
