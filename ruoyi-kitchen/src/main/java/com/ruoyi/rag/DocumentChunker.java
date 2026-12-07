package com.ruoyi.rag;

import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import static com.ruoyi.rag.RagTypes.*;

/** 长度单位是 Unicode code point，不冒充模型 Token。保留页与标题，固定上限。 */
@Component
public class DocumentChunker {
    private final RagProperties properties;
    public DocumentChunker(RagProperties properties) { this.properties = properties; }

    public List<Chunk> split(Long documentId, Long ownerId, String version, String title, List<Section> sections) {
        if (properties.getChunkOverlap() >= properties.getChunkSize()) {
            throw new IllegalArgumentException("overlap must be smaller than chunk size");
        }
        List<Chunk> chunks = new ArrayList<>();
        for (Section section : sections) {
            String text = section.text().replace("\r\n", "\n").replace('\r', '\n').strip();
            int[] points = text.codePoints().toArray();
            int start = 0;
            while (start < points.length) {
                int end = Math.min(points.length, start + properties.getChunkSize());
                if (properties.getSplitMode() == RagProperties.SplitMode.STRUCTURE && end < points.length) {
                    for (int j = end - 1; j > start + properties.getChunkSize() / 2; j--) {
                        if (points[j] == '\n' || points[j] == '。' || points[j] == '！' || points[j] == '？') {
                            end = j + 1;
                            break;
                        }
                    }
                }
                String content = new String(points, start, end - start).strip();
                if (!content.isBlank()) {
                    chunks.add(new Chunk(documentId + ":" + chunks.size(), documentId, ownerId, version,
                            title, section.heading(), section.page(), content));
                }
                if (chunks.size() > properties.getMaxChunks()) throw new IllegalArgumentException("文档片段过多");
                if (end == points.length) break;
                start = Math.max(start + 1, end - properties.getChunkOverlap());
            }
        }
        if (chunks.isEmpty()) throw new IllegalArgumentException("文档没有可索引文本");
        return chunks;
    }
}
