package com.ruoyi.domain.vo;

import com.ruoyi.domain.entity.RagDocument;
import lombok.Builder;
import lombok.Data;
import reactor.core.publisher.Flux;

import java.util.List;

@Data
@Builder
public class RagResponseVO {

    /** 问题 */
    private String question;

    /** 回答（流式） */
    private Flux<String> stream;

    /** 引用的文档列表 */
    private List<RagDocument> references;

    private List<com.ruoyi.rag.RagTypes.Source> sources;

    /** 状态 */
    private Integer status;

    /** 错误信息 */
    private String errorMsg;
}
