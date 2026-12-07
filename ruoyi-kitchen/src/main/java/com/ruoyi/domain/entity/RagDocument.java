package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("rag_document")
public class RagDocument {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档标题 */
    private String title;

    /** 文档内容 */
    private String content;

    /** 文档分类 */
    private String category;

    /** 嵌入向量（用于检索） */
    private String embedding;

    /** 已发布索引批次，与 ES 片段版本核对。 */
    private String indexVersion;

    /** 原始解析结构，用于不丢失页码的重新切分与索引。 */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String parsedSections;

    /** 创建用户ID */
    private Long userId;

    /** 状态：0-草稿 1-已发布 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
