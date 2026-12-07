package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("rag_ingest_task")
public class RagIngestTask {
    @TableId(type = IdType.INPUT) private String id;
    private Long documentId;
    private Long ownerId;
    private String indexName;
    private String state;
    private Integer attempts;
    private String executionToken;
    private LocalDateTime leaseUntil;
    private LocalDateTime nextAttemptAt;
    private String errorCode;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
