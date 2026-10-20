package com.blaise.practice.service;

import com.blaise.practice.service.QuestionImportService.RowError;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 导入失败时给老师看的两样东西（不连数据库，便于单元测试）：
 * <ul>
 *     <li>{@link #group}：把各行的问题按内容归类，成批出现的问题合成一条，先改影响行数最多的；</li>
 *     <li>{@link #build}：在老师上传的原文件上加一列“问题”，标出每个出错行的原因，
 *         老师直接在这份文件里改完重新上传（导入只读前 12 列，这一列会被忽略）。</li>
 * </ul>
 */
public final class ImportErrorReport {

    /** “问题”列的表头。 */
    public static final String ISSUE_HEADER = "问题（重新上传时忽略这一列）";
    /** 归类结果里每条最多列出多少个行号。 */
    static final int ROWS_IN_GROUP = 10;

    /** 墨水色系里的批改红（--pen-bg / --pen-strong），只用在 xlsx；xls 用最接近的内置色。 */
    private static final byte[] ISSUE_FILL = {(byte) 0xFC, (byte) 0xEA, (byte) 0xEC};
    private static final byte[] ISSUE_TEXT = {(byte) 0xA9, (byte) 0x16, (byte) 0x22};

    private ImportErrorReport() {
    }

    /** 同一条问题出现在哪些行。 */
    public static class ErrorGroup {
        private final String message;
        private final List<Integer> rows;

        ErrorGroup(String message, List<Integer> rows) {
            this.message = message;
            this.rows = rows;
        }

        public String getMessage() {
            return message;
        }

        public List<Integer> getRows() {
            return rows;
        }

        public int getCount() {
            return rows.size();
        }

        /** 例如“3、5、9”；超过 10 行只列前 10 个，后面加省略号（用不换行空格，换行时不会单独落到下一行）。 */
        public String getRowsText() {
            String head = rows.stream().limit(ROWS_IN_GROUP).map(String::valueOf).collect(Collectors.joining("、"));
            return rows.size() > ROWS_IN_GROUP ? head + "\u00A0…" : head;
        }
    }

    /** 可以放进 Session、供下载的错误报告。 */
    public static class Report implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String fileName;
        private final String contentType;
        private final byte[] content;

        Report(String fileName, String contentType, byte[] content) {
            this.fileName = fileName;
            this.contentType = contentType;
            this.content = content;
        }

        public String getFileName() {
            return fileName;
        }

        public String getContentType() {
            return contentType;
        }

        public byte[] getContent() {
            return content;
        }
    }

    /** 按问题内容归类：影响行数多的排前面，一样多时按第一次出现的行号。 */
    public static List<ErrorGroup> group(List<RowError> errors) {
        Map<String, List<Integer>> byMessage = new LinkedHashMap<>();
        for (RowError e : errors) {
            for (String msg : e.messages()) {
                List<Integer> rows = byMessage.computeIfAbsent(msg, k -> new ArrayList<>());
                if (!rows.contains(e.rowNum())) {
                    rows.add(e.rowNum());
                }
            }
        }
        return byMessage.entrySet().stream()
                .map(en -> new ErrorGroup(en.getKey(), en.getValue()))
                .sorted(Comparator.comparingInt(ErrorGroup::getCount).reversed()
                        .thenComparingInt(g -> g.getRows().get(0)))
                .toList();
    }

    /**
     * 在原文件第一个工作表的最后加一列“问题”。先清掉这一列的旧内容：
     * 老师可能上传的就是上一次的错误报告，已经改好的行不能留着旧问题。
     */
    public static Report build(byte[] original, List<RowError> errors, String originalName) throws IOException {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(original));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.getSheetAt(0);
            int col = QuestionRowParser.HEADERS.size();
            for (Row row : sheet) {
                Cell old = row.getCell(col);
                if (old != null) {
                    row.removeCell(old);
                }
            }

            Row header = sheet.getRow(sheet.getFirstRowNum());
            Cell h = header.createCell(col);
            h.setCellValue(ISSUE_HEADER);
            h.setCellStyle(issueStyle(wb, true));

            CellStyle issue = issueStyle(wb, false);
            for (RowError e : errors) {
                Row row = sheet.getRow(e.rowNum() - 1);
                if (row == null) {
                    row = sheet.createRow(e.rowNum() - 1);
                }
                Cell c = row.createCell(col);
                c.setCellValue(String.join("；", e.messages()));
                c.setCellStyle(issue);
            }
            sheet.setColumnWidth(col, 56 * 256);
            wb.setActiveSheet(0);
            wb.setSelectedTab(0);
            wb.write(out);

            boolean xlsx = wb instanceof XSSFWorkbook;
            return new Report(reportName(originalName, xlsx),
                    xlsx ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" : "application/vnd.ms-excel",
                    out.toByteArray());
        }
    }

    /** “Python题目.xlsx” → “Python题目-错误报告.xlsx”；重复上传报告时不叠加后缀。 */
    static String reportName(String originalName, boolean xlsx) {
        String ext = xlsx ? ".xlsx" : ".xls";
        String base = originalName == null || originalName.isBlank() ? "题目" : originalName.trim();
        int dot = base.lastIndexOf('.');
        if (dot > 0) {
            base = base.substring(0, dot);
        }
        // 浏览器可能带上路径（旧版 IE），只留文件名
        base = base.substring(Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\')) + 1);
        if (!base.endsWith("-错误报告")) {
            base += "-错误报告";
        }
        return base + ext;
    }

    private static CellStyle issueStyle(Workbook wb, boolean header) {
        CellStyle style = wb.createCellStyle();
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.TOP);
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = wb.createFont();
        font.setBold(header);
        if (style instanceof XSSFCellStyle xs && font instanceof XSSFFont xf) {
            xs.setFillForegroundColor(new XSSFColor(ISSUE_FILL, null));
            xf.setColor(new XSSFColor(ISSUE_TEXT, null));
        } else {
            style.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            font.setColor(IndexedColors.DARK_RED.getIndex());
        }
        style.setFont(font);
        return style;
    }
}
