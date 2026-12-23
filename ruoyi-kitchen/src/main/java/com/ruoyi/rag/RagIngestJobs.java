package com.ruoyi.rag;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.domain.entity.*;
import com.ruoyi.mapper.*;
import com.ruoyi.service.impl.RagServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import static com.ruoyi.rag.RagTypes.*;

/** 任务行兼作事务 Outbox：未被领取的持久任务会持续重新投递，不依赖一次消息发送。 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "rag.ingest", name = "enabled", havingValue = "true")
public class RagIngestJobs {
    private final RagIngestTaskMapper tasks;
    private final RagDocumentMapper documents;
    private final RagProperties config;
    private final RagIndexService index;
    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final ObjectProvider<RagServiceImpl> pipeline;
    private final TransactionTemplate transaction;
    private final Map<String, String> running = new ConcurrentHashMap<>();
    public record TaskMessage(String taskId, int attempt) { }

    public RagIngestJobs(RagIngestTaskMapper tasks, RagDocumentMapper documents, RagProperties config,
                         RagIndexService index, RabbitTemplate rabbit, ObjectMapper mapper,
                         ObjectProvider<RagServiceImpl> pipeline, PlatformTransactionManager manager) {
        this.tasks = tasks; this.documents = documents; this.config = config; this.index = index;
        this.rabbit = rabbit; this.mapper = mapper; this.pipeline = pipeline;
        transaction = new TransactionTemplate(manager);
    }

    public RagIngestTask enqueue(String title, List<Section> sections, Long owner) {
        RagRetriever.requireUser(owner);
        if (title == null || title.isBlank() || title.length() > 255) throw new IllegalArgumentException("标题为空或过长");
        String parsed;
        try { parsed = mapper.writeValueAsString(sections); }
        catch (java.io.IOException e) { throw new IllegalStateException(e); }
        return transaction.execute(tx -> {
            RagDocument doc = new RagDocument(); doc.setTitle(title); doc.setUserId(owner); doc.setStatus(0);
            doc.setContent(sections.stream().map(Section::text).collect(java.util.stream.Collectors.joining("\n\n")));
            doc.setParsedSections(parsed); doc.setCreateTime(LocalDateTime.now());
            if (documents.insert(doc) != 1) throw new IllegalStateException("文档保存失败");
            RagIngestTask task = new RagIngestTask(); task.setId(UUID.randomUUID().toString());
            task.setDocumentId(doc.getId()); task.setOwnerId(owner); task.setIndexName(index.indexName());
            task.setState("QUEUED"); task.setAttempts(0); task.setCreateTime(LocalDateTime.now());
            task.setUpdateTime(LocalDateTime.now()); task.setNextAttemptAt(LocalDateTime.now());
            if (tasks.insert(task) != 1) throw new IllegalStateException("入库任务保存失败");
            return task;
        });
    }

    public RagIngestTask get(String id, Long owner) {
        RagRetriever.requireUser(owner);
        return tasks.selectOne(new LambdaQueryWrapper<RagIngestTask>().eq(RagIngestTask::getId, id).eq(RagIngestTask::getOwnerId, owner));
    }

    public List<RagIngestTask> latest(Long owner) {
        RagRetriever.requireUser(owner);
        return tasks.selectList(new LambdaQueryWrapper<RagIngestTask>().eq(RagIngestTask::getOwnerId, owner)
                .orderByDesc(RagIngestTask::getCreateTime).last("LIMIT 100"));
    }

    @Scheduled(fixedDelayString = "${rag.ingest.publish-delay-ms:3000}", scheduler = "ragIngestScheduler")
    public void dispatch() {
        LocalDateTime now = LocalDateTime.now();
        // 租约到期重置；旧工作者发布时必须再次检查令牌。
        tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getState, "RUNNING")
                .lt(RagIngestTask::getLeaseUntil, now).set(RagIngestTask::getState, "QUEUED")
                .set(RagIngestTask::getNextAttemptAt, now).set(RagIngestTask::getErrorCode, "LEASE_EXPIRED"));
        tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getState, "QUEUED")
                .ge(RagIngestTask::getAttempts, config.getIngest().getMaxAttempts()).set(RagIngestTask::getState, "FAILED"));
        var ready = tasks.selectList(new LambdaQueryWrapper<RagIngestTask>().eq(RagIngestTask::getState, "QUEUED")
                .le(RagIngestTask::getNextAttemptAt, now).orderByAsc(RagIngestTask::getNextAttemptAt).last("LIMIT 20"));
        for (RagIngestTask task : ready) {
            try {
                CorrelationData correlation = new CorrelationData(task.getId() + ":" + UUID.randomUUID());
                rabbit.convertAndSend(RagIngestConfig.EXCHANGE, RagIngestConfig.KEY, new TaskMessage(task.getId(), task.getAttempts()), message -> {
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    message.getMessageProperties().setMessageId(task.getId()); return message;
                }, correlation);
                var confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
                if (!confirmation.isAck() || correlation.getReturned() != null) throw new IllegalStateException("消息未确认");
                // 消费者可能已领取，只延迟仍未领取的任务下一次投递。
                tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getId, task.getId())
                        .eq(RagIngestTask::getState, "QUEUED").eq(RagIngestTask::getAttempts, task.getAttempts())
                        .set(RagIngestTask::getNextAttemptAt, now.plusSeconds(30)));
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
            catch (Exception e) { log.warn("RAG 任务发布失败 taskId={}", task.getId()); }
        }
    }

    @Scheduled(fixedDelay = 10000, scheduler = "ragIngestScheduler")
    public void heartbeat() {
        running.forEach((id, token) -> {
            try {
                tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getId, id)
                        .eq(RagIngestTask::getState, "RUNNING").eq(RagIngestTask::getExecutionToken, token)
                        .ge(RagIngestTask::getLeaseUntil, LocalDateTime.now())
                        .set(RagIngestTask::getLeaseUntil, LocalDateTime.now().plusSeconds(config.getIngest().getLeaseSeconds())));
            } catch (RuntimeException e) { log.warn("RAG 任务续租失败 taskId={}", id); }
        });
    }

    @RabbitListener(queues = RagIngestConfig.QUEUE, ackMode = "AUTO", concurrency = "1")
    public void consume(TaskMessage message) {
        String taskId = message.taskId();
        String token = UUID.randomUUID().toString();
        int claimed = tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getId, taskId)
                .eq(RagIngestTask::getState, "QUEUED").lt(RagIngestTask::getAttempts, config.getIngest().getMaxAttempts())
                .eq(RagIngestTask::getAttempts, message.attempt())
                .set(RagIngestTask::getState, "RUNNING").set(RagIngestTask::getExecutionToken, token)
                .setSql("attempts = attempts + 1").set(RagIngestTask::getUpdateTime, LocalDateTime.now())
                .set(RagIngestTask::getLeaseUntil, LocalDateTime.now().plusSeconds(config.getIngest().getLeaseSeconds())));
        if (claimed != 1) return;
        running.put(taskId, token);
        try {
            RagIngestTask task = tasks.selectById(taskId);
            if (!Objects.equals(task.getIndexName(), index.indexName())) throw new IllegalArgumentException("INDEX_CONFIG_CHANGED");
            pipeline.getObject().reindexGuarded(task.getDocumentId(), task.getOwnerId(), publication -> publish(taskId, token, publication));
        } catch (RuntimeException e) {
            RagIngestTask task = tasks.selectById(taskId);
            boolean failed = e instanceof IllegalArgumentException || task.getAttempts() >= config.getIngest().getMaxAttempts();
            tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getId, taskId)
                    .eq(RagIngestTask::getState, "RUNNING").eq(RagIngestTask::getExecutionToken, token)
                    .set(RagIngestTask::getState, failed ? "FAILED" : "QUEUED")
                    .set(RagIngestTask::getErrorCode, e.getClass().getSimpleName())
                    .set(RagIngestTask::getNextAttemptAt, LocalDateTime.now().plusSeconds(10L * task.getAttempts()))
                    .set(RagIngestTask::getUpdateTime, LocalDateTime.now()));
            log.warn("RAG 入库执行失败 taskId={}", taskId);
        } finally { running.remove(taskId, token); }
    }

    /** 同一短事务内锁任务行、校验租约、发布文档并结束任务，过期执行者不能发布。 */
    public void publish(String id, String token, Runnable publication) {
        transaction.executeWithoutResult(tx -> {
            RagIngestTask task = tasks.selectOne(new LambdaQueryWrapper<RagIngestTask>().eq(RagIngestTask::getId, id).last("FOR UPDATE"));
            if (task == null || !"RUNNING".equals(task.getState()) || !token.equals(task.getExecutionToken())
                    || task.getLeaseUntil() == null || task.getLeaseUntil().isBefore(LocalDateTime.now())) {
                throw new IllegalStateException("任务租约失效");
            }
            publication.run();
            if (tasks.update(null, new LambdaUpdateWrapper<RagIngestTask>().eq(RagIngestTask::getId, id)
                    .eq(RagIngestTask::getExecutionToken, token).set(RagIngestTask::getState, "SUCCEEDED")
                    .set(RagIngestTask::getErrorCode, null).set(RagIngestTask::getUpdateTime, LocalDateTime.now())) != 1) {
                throw new IllegalStateException("任务状态写入失败");
            }
        });
    }
}
