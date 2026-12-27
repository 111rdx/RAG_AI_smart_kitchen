package com.ruoyi.supply;

import com.ruoyi.rag.DocumentParser;
import com.ruoyi.rag.RagProperties;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class SupplyEvalDocumentTest {
    private final EvalDocument documents = new EvalDocument(new DocumentParser(new RagProperties()));

    private MockMultipartFile word(String... paragraphs) throws Exception {
        try (var doc = new XWPFDocument(); var out = new ByteArrayOutputStream()) {
            for (String text : paragraphs) doc.createParagraph().createRun().setText(text);
            doc.write(out);
            return new MockMultipartFile("file","采购.docx","",out.toByteArray());
        }
    }

    @Test void questionListAndAnswers() throws Exception {
        var input = word("内部练习","1. MAT-002 库存多少？","参考答案：1200 包",
                "第2题：问：MAT-001 单价？ 答：18 元","Q3: 能查库存吗？","A: 需澄清","哪些门店受影响？");
        var result = documents.extract(input,false);
        assertEquals(1,result.skipped());
        assertEquals(4,result.items().size());
        assertEquals("MAT-002 库存多少？",result.items().get(0).question());
        assertEquals("1200 包",result.items().get(0).reference());
        assertEquals("18 元",result.items().get(1).reference());
        assertEquals("需澄清",result.items().get(2).reference());
        assertNull(result.items().get(3).reference());
        assertTrue(result.items().get(3).source().contains("采购.docx"));
        var plain = word("查原料库存","查受影响门店");
        assertThrows(IllegalArgumentException.class,()->documents.extract(plain,false));
        assertEquals(2,documents.extract(plain,true).items().size());
    }

    @Test void templateAndInvalidFiles() throws Exception {
        var file = new MockMultipartFile("file","题库.DOCX","",EvalDocument.template());
        var preview = documents.extract(file,false);
        assertEquals(4,preview.items().size());
        assertEquals("1200 包",preview.items().get(0).reference());
        assertThrows(IllegalArgumentException.class,()->documents.extract(
                new MockMultipartFile("file","fake.docx","",new byte[]{1,2,3}),false));
        assertThrows(IllegalArgumentException.class,()->documents.extract(
                new MockMultipartFile("file","bad.doc","",new byte[]{1}),false));
        var tooMany = word(java.util.Collections.nCopies(201,"问题：多少？").toArray(String[]::new));
        assertThrows(IllegalArgumentException.class,()->documents.extract(tooMany,false));
    }

    @Test void textPdfWithBlankCover() throws Exception {
        try (var pdf = new PDDocument(); var out = new ByteArrayOutputStream()) {
            pdf.addPage(new PDPage());
            var second = new PDPage();
            pdf.addPage(second);
            try (var stream = new PDPageContentStream(pdf,second)) {
                stream.beginText();
                stream.setFont(PDType1Font.HELVETICA,12);
                stream.newLineAtOffset(50,700);
                stream.showText("Q1: MAT-002 stock?");
                stream.newLineAtOffset(0,-20);
                stream.showText("A: 1200");
                stream.endText();
            }
            pdf.save(out);
            var preview = documents.extract(new MockMultipartFile("file","a.pdf","",out.toByteArray()),false);
            assertEquals(1,preview.blankPages());
            assertEquals("MAT-002 stock?",preview.items().get(0).question());
            assertEquals("1200",preview.items().get(0).reference());
            assertTrue(preview.items().get(0).source().contains("第 2 页"));
        }
    }
}
