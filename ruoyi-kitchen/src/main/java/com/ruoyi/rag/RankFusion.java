package com.ruoyi.rag;

import java.util.*;
import static com.ruoyi.rag.RagTypes.*;

public final class RankFusion {
    private RankFusion() { }
    public static List<Hit> rrf(List<List<Hit>> rankings, int constant) {
        Map<String, Hit> values = new HashMap<>();
        Map<String, Double> scores = new HashMap<>();
        for (List<Hit> ranking : rankings) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < ranking.size(); i++) {
                Hit hit = ranking.get(i);
                String id = hit.chunk().chunkId();
                if (!seen.add(id)) continue;
                values.putIfAbsent(id, hit);
                scores.merge(id, 1.0 / (constant + i + 1), Double::sum);
            }
        }
        return scores.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey()))
                .map(e -> new Hit(values.get(e.getKey()).chunk(), e.getValue(), null)).toList();
    }
}
