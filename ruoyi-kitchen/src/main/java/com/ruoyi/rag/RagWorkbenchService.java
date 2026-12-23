package com.ruoyi.rag;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.mapper.RagDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

/** 工作台只读视图；不探测外部模型，不公开服务地址或密钥。 */
@Service
@RequiredArgsConstructor
public class RagWorkbenchService {
    private final RagDocumentMapper documents;
    private final RagIndexService index;
    private final RagProperties properties;

    public record CorpusSnapshot(int publishedDocuments, String fingerprint) { }
    public CorpusSnapshot corpus(Long owner) {
        RagRetriever.requireUser(owner);
        List<RagDocument> published = documents.selectList(new LambdaQueryWrapper<RagDocument>()
                .eq(RagDocument::getUserId, owner).eq(RagDocument::getStatus, 1)
                .select(RagDocument::getId, RagDocument::getIndexVersion).orderByAsc(RagDocument::getId));
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            for (RagDocument document : published) {
                digest.update((document.getId() + ":" + document.getIndexVersion() + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            return new CorpusSnapshot(published.size(), java.util.HexFormat.of().formatHex(digest.digest()));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    public record EmbeddingConfig(String provider, String model, int dimensions, String revision) { }
    public record Config(String index, String mode, String splitMode, int chunkSize, int overlap, int topK,
                         int candidateK, int contextChars, boolean rerankEnabled, boolean asyncIngestEnabled,
                         int maxFileMb, int maxDocumentChars, int maxChunks, int generationTimeoutSeconds,
                         EmbeddingConfig embedding, Long userId) { }
    public Config config(Long owner) {
        RagRetriever.requireUser(owner);
        var embedding = properties.getEmbedding();
        return new Config(index.indexName(), properties.getMode().name(), properties.getSplitMode().name(),
                properties.getChunkSize(), properties.getChunkOverlap(), properties.getTopK(), properties.getCandidateK(),
                properties.getContextChars(), properties.getRerank().isEnabled(), properties.getIngest().isEnabled(),
                properties.getMaxFileMb(), properties.getMaxDocumentChars(), properties.getMaxChunks(),
                properties.getGenerationTimeoutSeconds(), new EmbeddingConfig(embedding.getProvider(),
                embedding.getModel(), embedding.getDimensions(), embedding.getRevision()), owner);
    }

    public record DocumentDetail(Long documentId, String title, Integer status, String version,
                                 LocalDateTime createTime, int parsedCharacters, String index,
                                 List<RagIndexService.IndexedChunk> chunks) { }
    public DocumentDetail document(Long id, Long owner) {
        RagRetriever.requireUser(owner);
        RagDocument document = documents.selectOne(new LambdaQueryWrapper<RagDocument>()
                .eq(RagDocument::getId, id).eq(RagDocument::getUserId, owner));
        if (document == null) throw new IllegalArgumentException("文档不存在或不属于当前账号");
        String content = document.getContent();
        var chunks = Integer.valueOf(1).equals(document.getStatus())
                ? index.documentChunks(id, owner, document.getIndexVersion()) : List.<RagIndexService.IndexedChunk>of();
        return new DocumentDetail(id, document.getTitle(), document.getStatus(), document.getIndexVersion(),
                document.getCreateTime(), content == null ? 0 : content.codePointCount(0, content.length()), index.indexName(), chunks);
    }
}
