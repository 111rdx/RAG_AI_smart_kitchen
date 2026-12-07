package com.ruoyi.rag;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.mapper.RagDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static com.ruoyi.rag.RagTypes.*;
import static com.ruoyi.rag.RagProperties.RetrievalMode;

@Service
@RequiredArgsConstructor
public class RagRetriever {
    private final RagProperties properties;
    private final RagEmbeddingService embeddings;
    private final RagIndexService index;
    private final RagReranker reranker;
    private final RagDocumentMapper documents;
    private final DocumentChunker chunker;
    private final DocumentParser parser;

    public Retrieval retrieve(String question, Long owner, RetrievalMode mode, boolean rerank) {
        requireUser(owner);
        if (question == null || question.isBlank() || question.length() > 2000) throw new IllegalArgumentException("问题为空或过长");
        Map<String, Long> times = new LinkedHashMap<>();
        long all = System.nanoTime(), stage = all;
        List<Hit> hits;
        if (mode == RetrievalMode.LIKE) {
            hits = like(question, owner);
            times.put("like", elapsed(stage));
        } else {
            List<Hit> lexical = mode == RetrievalMode.VECTOR ? List.of() : index.lexical(question, owner);
            times.put("bm25", elapsed(stage)); stage = System.nanoTime();
            List<Hit> vector = List.of();
            if (mode != RetrievalMode.BM25) {
                List<Float> query = embeddings.query(question);
                times.put("embedding", elapsed(stage)); stage = System.nanoTime();
                vector = index.vector(query, owner);
                times.put("vector", elapsed(stage)); stage = System.nanoTime();
            }
            hits = mode == RetrievalMode.HYBRID ? RankFusion.rrf(List.of(lexical, vector), properties.getRrfConstant())
                    : mode == RetrievalMode.VECTOR ? vector : lexical;
            // 索引不是权限事实源。ES 的预过滤之外再次校验删除、归属及已发布版本。
            hits = validate(hits, owner).stream().limit(properties.getCandidateK()).toList();
            times.put("fusionAndValidation", elapsed(stage));
        }
        stage = System.nanoTime();
        if (rerank) hits = reranker.rerank(question, hits);
        times.put("rerank", elapsed(stage));
        hits = hits.stream().limit(properties.getTopK()).toList();
        List<Source> sources = new ArrayList<>();
        int remaining = properties.getContextChars();
        for (Hit hit : hits) {
            Chunk c = hit.chunk();
            // 不截断片段以免丢失限制条件；预算不足时跳过。
            int cost = c.content().length() + c.title().length() + c.heading().length() + 80;
            if (cost > remaining) continue;
            sources.add(new Source("S" + (sources.size() + 1), c.chunkId(), c.documentId(), c.title(), c.heading(), c.page(), c.content()));
            remaining -= cost;
        }
        times.put("total", elapsed(all));
        return new Retrieval(hits, List.copyOf(sources), mode.name(), rerank, index.indexName(),
                properties.getEmbedding().getModel(), times);
    }

    private List<Hit> validate(List<Hit> hits, Long owner) {
        if (hits.isEmpty()) return hits;
        var ids = hits.stream().map(h -> h.chunk().documentId()).distinct().toList();
        Map<Long, RagDocument> active = documents.selectList(new LambdaQueryWrapper<RagDocument>()
                .in(RagDocument::getId, ids).eq(RagDocument::getUserId, owner).eq(RagDocument::getStatus, 1))
                .stream().collect(Collectors.toMap(RagDocument::getId, Function.identity()));
        return hits.stream().filter(h -> {
            RagDocument d = active.get(h.chunk().documentId());
            return d != null && Objects.equals(d.getIndexVersion(), h.chunk().version());
        }).toList();
    }

    private List<Hit> like(String query, Long owner) {
        var docs = documents.selectList(new LambdaQueryWrapper<RagDocument>().eq(RagDocument::getUserId, owner)
                .eq(RagDocument::getStatus, 1).and(w -> w.like(RagDocument::getContent, query).or().like(RagDocument::getTitle, query))
                .orderByDesc(RagDocument::getCreateTime).last("LIMIT " + properties.getCandidateK()));
        List<Hit> hits = new ArrayList<>();
        for (RagDocument d : docs) {
            for (Chunk chunk : chunker.split(d.getId(), owner, d.getIndexVersion(), d.getTitle(), parser.text(d.getContent()))) {
                hits.add(new Hit(chunk, 0, null));
                if (hits.size() >= properties.getCandidateK()) return hits;
            }
        }
        return hits;
    }
    public static void requireUser(Long user) {
        if (user == null || user <= 0) throw new IllegalArgumentException("请先登录后访问私人知识库");
    }
    private long elapsed(long since) { return (System.nanoTime() - since) / 1_000_000; }
}
