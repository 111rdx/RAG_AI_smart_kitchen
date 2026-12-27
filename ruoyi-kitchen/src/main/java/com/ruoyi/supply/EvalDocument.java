package com.ruoyi.supply;

import com.ruoyi.rag.DocumentParser;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

import static com.ruoyi.supply.EvalCase.require;

/** 只做文本提取与分题，不写入 RAG 知识库、不调用被测模型，不决定标准答案。 */
@Component
public class EvalDocument {
    private final DocumentParser parser;

    public EvalDocument(DocumentParser parser) { this.parser = parser; }

    public record Item(String question, String reference, String source) {}
    public record Preview(List<Item> items, int skipped, int blankPages) {}

    private static final Pattern NUMBER = Pattern.compile(
            "^(?:第\\s*[0-9一二三四五六七八九十百]+\\s*题[：:、.．]?|[（(]\\d{1,4}[）)]|\\d{1,4}[、.．)）:：](?!\\d)|[•●▪])\\s*");
    private static final Pattern QUESTION = Pattern.compile(
            "^(?:问题|题目|问|question|q)\\s*\\d{0,4}\\s*[:：.、]\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANSWER = Pattern.compile(
            "(?:参考答案|标准答案|预期答案|参考回答|答案|答|\\banswer|\\ba)\\s*\\d{0,4}\\s*[:：]\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAGE = Pattern.compile("^(?:第\\s*\\d+\\s*页|[-—]?\\s*\\d+\\s*(?:/\\s*\\d+|[-—])?)$");

    public Preview extract(MultipartFile file, boolean lines) {
        String name = Objects.toString(file.getOriginalFilename(),"").replace('\\','/');
        name = name.substring(name.lastIndexOf('/')+1).strip();
        require(name.toLowerCase(Locale.ROOT).matches(".+\\.(pdf|docx)"), "仅支持 Word (.docx) 和文本型 PDF，旧版 .doc 请先另存为 .docx");
        require(!file.isEmpty() && file.getSize() <= 10*1024*1024, "文档不能为空，且不得超过 10 MB");
        var reader = new Reader(lines);
        try {
            for (var section : parser.parse(file)) {
                if (section.page() != null && section.text().isBlank()) reader.blankPages++;
                int n = 0;
                for (String line : section.text().split("\\R")) {
                    n++;
                    String location = section.page() == null ? "段落 " + (++reader.paragraph)
                            : "第 " + section.page() + " 页 · 行 " + n;
                    reader.accept(line.strip(), name.substring(0, Math.min(name.length(),180)) + " · " + location);
                }
            }
        } catch (IllegalArgumentException e) {
            if (e.getCause() != null) throw new IllegalArgumentException("请检查文档格式，或先解除文件打开密码");
            throw e;
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("无法读取文档，请确认文件格式正确且未加密");
        }
        reader.flush();
        require(!reader.items.isEmpty(), "未识别到题目。请用题号、“问题：”或问号分隔，也可以选择每行一题");
        return new Preview(reader.items, reader.skipped, reader.blankPages);
    }

    private static final class Reader {
        final boolean lines;
        final List<Item> items = new ArrayList<>();
        final StringBuilder q = new StringBuilder(), a = new StringBuilder();
        String source;
        boolean answering;
        int skipped, blankPages, paragraph;

        Reader(boolean lines) { this.lines = lines; }

        void flush() {
            if (!q.isEmpty()) {
                require(items.size() < 200, "题目超过 200 道，请分成多个文档");
                require(q.length() <= 500, "题目超过 500 字，请检查分题格式：" + source);
                require(a.length() <= 2000, "参考答案超过 2000 字，请精简或检查分题格式：" + source);
                items.add(new Item(q.toString(), a.isEmpty() ? null : a.toString(), source));
            }
            q.setLength(0);
            a.setLength(0);
            answering = false;
        }

        void accept(String raw, String location) {
            if (raw.isBlank() || PAGE.matcher(raw).matches()) return;
            String line = NUMBER.matcher(raw).replaceFirst("");
            boolean numbered = !line.equals(raw);
            String body = QUESTION.matcher(line).replaceFirst("").strip();
            boolean marked = numbered || !body.equals(line);
            if (body.isBlank()) return;
            var answer = ANSWER.matcher(body);
            boolean labeled = answer.find();
            if (labeled && answer.start()==0) {
                if (q.isEmpty()) { skipped++; return; }
                answering = true;
                append(a,body.substring(answer.end()));
                return;
            }
            // Word 表格由共用解析器按单元格输出，支持“题目 | 答案”和“序号 | 题目 | 答案”。
            String[] columns = body.split("\\s*\\|\\s*", -1);
            if (columns.length >= 2) {
                int first = columns.length >= 3 && columns[0].matches("\\d+|序号|编号") ? 1 : 0;
                if (columns[first].matches("问题|题目|题干|问|Question")) { skipped++; return; }
                if (!columns[first].isBlank()) {
                    flush();
                    source = location;
                    append(q, QUESTION.matcher(columns[first]).replaceFirst(""));
                    append(a, ANSWER.matcher(String.join(" | ", Arrays.copyOfRange(columns, first+1, columns.length))).replaceFirst(""));
                    flush();
                }
                return;
            }
            String questionPart = labeled ? body.substring(0,answer.start()).strip() : body;
            boolean endsQuestion = questionPart.endsWith("？") || questionPart.endsWith("?");
            boolean wrapped = !q.isEmpty() && !answering && !q.toString().matches("(?s).*[?？。！!]$");
            if (lines || marked || (endsQuestion || labeled) && !wrapped) {
                flush();
                source = location;
                append(q,questionPart);
            } else if (answering) {
                append(a,body);
                return;
            } else if (wrapped) {
                append(q,questionPart);
            } else {
                skipped++;
                return;
            }
            if (labeled) {
                answering = true;
                append(a,body.substring(answer.end()));
            }
        }

        private void append(StringBuilder target, String value) {
            if (value.isBlank()) return;
            if (!target.isEmpty()) target.append(' ');
            target.append(value.strip());
            require(target.length() <= (target == q ? 500 : 2000), "单题或参考答案过长，请检查分题格式：" + source);
        }
    }

    static byte[] template() throws IOException {
        try (var doc = new XWPFDocument(); var bytes = new ByteArrayOutputStream()) {
            var title = doc.createParagraph().createRun();
            title.setText("膳链智审  /  评测题库");
            title.setColor("087C71");
            title.setBold(true);
            title.setFontSize(18);
            var guide = doc.createParagraph().createRun();
            guide.setText("每行填写一道题。参考答案可留空，导入后再标注。请先替换下方示例，并核实目录版本。");
            guide.setColor("536A7B");
            var rows = List.of(List.of("问题","参考答案"), List.of("MAT-002 目前的库存是多少？","1200 包"),
                    List.of("MAT-001 的每包采购单价是多少？","18 元"), List.of("能帮我看看库存吗？","需澄清"),
                    List.of("MAT-001 换成 MAT-003 有何风险？","BLOCK，新增小麦过敏原"));
            var table = doc.createTable(rows.size(),2);
            table.setWidth("100%");
            for (int i=0; i<rows.size(); i++) {
                for (int j=0; j<2; j++) {
                    var cell = table.getRow(i).getCell(j);
                    cell.setWidth(j==0 ? "65%" : "35%");
                    var run = cell.getParagraphs().get(0).createRun();
                    run.setText(rows.get(i).get(j));
                    run.setBold(i==0);
                    if (i==0) cell.setColor("DDF3EF");
                }
            }
            doc.write(bytes);
            return bytes.toByteArray();
        }
    }
}
