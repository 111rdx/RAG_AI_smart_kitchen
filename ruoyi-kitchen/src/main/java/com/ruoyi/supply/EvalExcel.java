package com.ruoyi.supply;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import static com.ruoyi.supply.EvalCase.require;

final class EvalExcel {
    private static final List<String> KEYS = List.of("question","code","tools","target","risk","reason","stock","price",
            "supplier","dishes","stores","candidates","evidence","missing","clarify","pending","reference","source");
    private static final List<String> LABELS = List.of("问题","原料编码","工具列表","替代编码","风险","提示关键词","库存包数","每包报价",
            "供应商","菜品数","门店列表","候选编码列表","证据关键词","预期缺绑定","预期澄清","待标注","参考答案","来源");
    private static final ObjectMapper JSON = new ObjectMapper();

    static byte[] export(List<EvalCase> cases) {
        try (var book = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
            var sheet = book.createSheet("评测标注");
            var header = sheet.createRow(0);
            var style = book.createCellStyle();
            style.setFillForegroundColor(IndexedColors.LIGHT_TURQUOISE.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            for (int j=0; j<KEYS.size(); j++) {
                var cell = header.createCell(j);
                cell.setCellValue(LABELS.get(j));
                cell.setCellStyle(style);
                sheet.setColumnWidth(j,(j==0 ? 56 : j==2 || j==10 || j==11 ? 32 : 18)*256);
            }
            sheet.createFreezePane(1,1);
            int i=0;
            for (var c : cases) {
                var row = sheet.createRow(++i);
                JsonNode data = JSON.valueToTree(c);
                for (int j=0; j<KEYS.size(); j++) {
                    var v = data.path(KEYS.get(j));
                    if (v.isMissingNode() || v.isNull()) continue;
                    row.createCell(j).setCellValue(v.isArray() ? v.toString() : v.asText());
                }
            }
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) { throw new IllegalStateException("无法生成工作簿", e); }
    }

    static ArrayNode parse(byte[] bytes) {
        require(bytes.length > 0 && bytes.length <= 2*1024*1024, "请选择 2 MB 以内的 xlsx 文件");
        var cases = JSON.createArrayNode();
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            require(book.getNumberOfSheets()==1, "请保留一张标注工作表");
            var sheet = book.getSheetAt(0);
            require(sheet.getLastRowNum() <= 200, "工作表最多 200 题");
            int columns = sheet.getRow(0) != null && sheet.getRow(0).getLastCellNum() == 15 ? 15 : KEYS.size();
            for (int i=0; i<=sheet.getLastRowNum(); i++) {
                var row = sheet.getRow(i);
                if (i>0 && row==null) continue;
                require(row!=null && row.getLastCellNum()<=columns, "列数不正确，请使用导出模板");
                var item = JSON.createObjectNode();
                for (int j=0; j<columns; j++) {
                    String key = KEYS.get(j);
                    var cell = row.getCell(j);
                    require(cell==null || cell.getCellType()!=CellType.FORMULA, "不支持公式，请粘贴为值");
                    String value = cell==null ? "" : cell.getCellType()==CellType.NUMERIC
                            ? BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString() : cell.toString().strip();
                    if (i==0) {
                        require(LABELS.get(j).equals(value), "表头不一致，请使用导出模板");
                        continue;
                    }
                    if (value.isEmpty()) continue;
                    try {
                        switch (key) {
                            case "tools","stores","candidates" -> {
                                if (value.startsWith("[")) item.set(key,JSON.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(value));
                                else item.set(key,JSON.valueToTree(value.split("\\s*[,，、]\\s*")));
                            }
                            case "stock","dishes" -> item.put(key,Integer.parseInt(value));
                            case "price" -> item.put(key,new BigDecimal(value));
                            case "missing","clarify","pending" -> {
                                require(value.matches("(?i)true|false|是|否|1|0"), "布尔值错误");
                                item.put(key,value.matches("(?i)true|是|1"));
                            }
                            default -> item.put(key,value);
                        }
                    } catch (IOException | IllegalArgumentException error) {
                        throw new IllegalArgumentException("第 " + (i+1) + " 行的“" + LABELS.get(j) + "”格式有误");
                    }
                }
                if (!item.isEmpty()) cases.add(item);
            }
            return cases;
        } catch (IllegalArgumentException e) { throw e; }
        catch (Exception e) { throw new IllegalArgumentException("无法解析，请使用导出的 xlsx 模板"); }
    }
}
