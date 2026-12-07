package com.ruoyi.rag;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import static com.ruoyi.rag.RagTypes.*;

@Component
public class DocumentParser {
    private final RagProperties properties;
    public DocumentParser(RagProperties properties) { this.properties = properties; }

    public List<Section> parse(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > properties.getMaxFileMb() * 1024L * 1024) {
            throw new IllegalArgumentException("文件为空或超过大小上限");
        }
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
        try (InputStream input = file.getInputStream()) { //Java语法糖：防止内存外泄
            List<Section> sections = new ArrayList<>();
            if (name.endsWith(".pdf")) { //开源pdfBox
                try (PDDocument pdf = PDDocument.load(input)) {
                    PDFTextStripper stripper = new PDFTextStripper();
                    for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                        stripper.setStartPage(page); stripper.setEndPage(page);
                        sections.add(new Section("", page, stripper.getText(pdf)));
                        if (sections.stream().mapToLong(s -> s.text().length()).sum() > properties.getMaxDocumentChars()) {
                            throw new IllegalArgumentException("解析文字超过上限");
                        }
                    }
                }
            } else if (name.endsWith(".docx")) {
                try (XWPFDocument word = new XWPFDocument(input)) {
                    String heading = "";
                    StringBuilder text = new StringBuilder();
                    for (IBodyElement element : word.getBodyElements()) {
                        if (element instanceof XWPFParagraph paragraph) {
                            if (paragraph.getStyle() != null && paragraph.getStyle().toLowerCase(Locale.ROOT).startsWith("heading")) {
                                if (!text.isEmpty()) sections.add(new Section(heading, null, text.toString()));
                                text.setLength(0); heading = paragraph.getText();
                            }
                            text.append(paragraph.getText()).append('\n');
                        } else if (element instanceof XWPFTable table) {
                            for (XWPFTableRow row : table.getRows()) {
                                text.append(String.join(" | ", row.getTableCells().stream().map(XWPFTableCell::getText).toList())).append('\n');
                            }
                        }
                        if (text.length() > properties.getMaxDocumentChars()) throw new IllegalArgumentException("文档过长");
                    }
                    sections.add(new Section(heading, null, text.toString()));
                }
            } else if (name.endsWith(".txt") || name.endsWith(".md")) {
                String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(input.readAllBytes())).toString();
                sections = text(text);
            } else {
                throw new IllegalArgumentException("仅支持 TXT、Markdown、文本 PDF 和 DOCX");
            }
            validate(sections);
            return sections;
        } catch (IOException e) {
            throw new IllegalArgumentException("文件无法解析，请检查实际格式或 UTF-8 编码", e);
        }
    }

    public List<Section> text(String text) {
        if (text == null || text.isBlank() || text.length() > properties.getMaxDocumentChars()) {
            throw new IllegalArgumentException("文本为空或过长");
        }
        List<Section> sections = new ArrayList<>();
        String heading = "";
        StringBuilder current = new StringBuilder();
        for (String line : text.replace("\r\n", "\n").split("\n", -1)) {
            if (properties.getSplitMode() == RagProperties.SplitMode.STRUCTURE && line.matches("^#{1,6}\\s+.*")) {
                if (!current.isEmpty()) sections.add(new Section(heading, null, current.toString()));
                current.setLength(0); heading = line.replaceFirst("^#{1,6}\\s+", "");
            }
            current.append(line).append('\n');
        }
        sections.add(new Section(heading, null, current.toString()));
        return sections;
    }

    private void validate(List<Section> sections) {
        long length = sections.stream().mapToLong(s -> s.text().length()).sum();
        if (length > properties.getMaxDocumentChars()) throw new IllegalArgumentException("解析文字超过上限");
        if (sections.stream().allMatch(s -> s.text().isBlank())) {
            throw new IllegalArgumentException("没有可提取文字，扫描 PDF 需先 OCR");
        }
    }
}
