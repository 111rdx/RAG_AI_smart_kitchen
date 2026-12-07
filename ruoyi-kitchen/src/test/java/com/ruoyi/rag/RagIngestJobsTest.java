package com.ruoyi.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.domain.entity.RagIngestTask;
import com.ruoyi.mapper.*;
import com.ruoyi.service.impl.RagServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagIngestJobsTest {
    @org.junit.jupiter.api.BeforeAll
    static void initializeMybatisMetadata() {
        var configuration = new org.apache.ibatis.session.Configuration();
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(configuration, "test"), RagIngestTask.class);
    }
    @SuppressWarnings("unchecked")
    @Test void expiredWorkerCannotPublishAndTransactionRollsBack() {
        var tasks = mock(RagIngestTaskMapper.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var task = new RagIngestTask(); task.setState("RUNNING"); task.setExecutionToken("new-worker");
        task.setLeaseUntil(LocalDateTime.now().plusMinutes(1));
        when(tasks.selectOne(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(task);
        var jobs = new RagIngestJobs(tasks, mock(RagDocumentMapper.class), new RagProperties(), mock(RagIndexService.class),
                mock(RabbitTemplate.class), new ObjectMapper(), mock(ObjectProvider.class), manager);
        var published = new AtomicBoolean();
        assertThrows(IllegalStateException.class, () -> jobs.publish("task", "old-worker", () -> published.set(true)));
        assertFalse(published.get()); verify(manager).rollback(any()); verify(manager, never()).commit(any());
    }

    @SuppressWarnings("unchecked")
    @Test void publicationAndTaskCompletionShareTransaction() {
        var tasks = mock(RagIngestTaskMapper.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var task = new RagIngestTask(); task.setState("RUNNING"); task.setExecutionToken("worker");
        task.setLeaseUntil(LocalDateTime.now().plusMinutes(1));
        when(tasks.selectOne(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(task);
        when(tasks.update(isNull(), any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(1);
        var jobs = new RagIngestJobs(tasks, mock(RagDocumentMapper.class), new RagProperties(), mock(RagIndexService.class),
                mock(RabbitTemplate.class), new ObjectMapper(), mock(ObjectProvider.class), manager);
        var published = new AtomicBoolean();
        jobs.publish("task", "worker", () -> published.set(true));
        assertTrue(published.get()); verify(manager).commit(any());
    }

    @SuppressWarnings("unchecked")
    @Test void duplicateMessageDoesNotInvokeIndexing() {
        var tasks = mock(RagIngestTaskMapper.class);
        ObjectProvider<RagServiceImpl> pipeline = mock(ObjectProvider.class);
        var jobs = new RagIngestJobs(tasks, mock(RagDocumentMapper.class), new RagProperties(), mock(RagIndexService.class),
                mock(RabbitTemplate.class), new ObjectMapper(), pipeline, mock(PlatformTransactionManager.class));
        jobs.consume(new RagIngestJobs.TaskMessage("already-running", 0));
        verifyNoInteractions(pipeline);
    }
}
