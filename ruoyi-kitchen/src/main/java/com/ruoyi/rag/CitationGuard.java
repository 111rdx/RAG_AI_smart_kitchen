package com.ruoyi.rag;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import static com.ruoyi.rag.RagTypes.*;

/** 只检查编号合法性，不将其视为语义有据性的证明。 */
public final class CitationGuard {
    private static final Pattern CITATION = Pattern.compile("\\[S(\\d+)\\]");
    private CitationGuard() { }
    public static boolean valid(String answer, List<Source> sources) {
        if (answer == null || answer.isBlank()) return false;
        Set<String> allowed = sources.stream().map(Source::sourceId).collect(Collectors.toSet());
        var matcher = CITATION.matcher(answer);
        boolean found = false;
        while (matcher.find()) {
            found = true;
            if (!allowed.contains("S" + matcher.group(1))) return false;
        }
        return found;
    }
}
