package com.blaise.practice.service;

import com.blaise.practice.service.ImportErrorReport.ErrorGroup;
import com.blaise.practice.service.ImportErrorReport.Report;
import com.blaise.practice.service.QuestionImportService.RowError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportErrorReportTest {

    private static final int ISSUE_COL = QuestionRowParser.HEADERS.size();

    @Test
    void groupsSameMessageAndSortsByRowCount() {
        List<ErrorGroup> groups = ImportErrorReport.group(List.of(
                new RowError(3, List.of("知识点“装饰器”不存在")),
                new RowError(4, List.of("答案 E 不在选项里")),
                new RowError(5, List.of("知识点“装饰器”不存在", "请填写题干")),
                new RowError(9, List.of("知识点“装饰器”不存在"))));
        assertEquals(3, groups.size());
        assertEquals("知识点“装饰器”不存在", groups.get(0).getMessage());
        assertEquals(List.of(3, 5, 9), groups.get(0).getRows());
        // 都只有一行时按第一次出现的行号排
        assertEquals("答案 E 不在选项里", groups.get(1).getMessage());
        assertEquals("请填写题干", groups.get(2).getMessage());
    }

    @Test
    void rowsTextListsAtMostTenRows() {
        List<RowError> errors = IntStream.rangeClosed(2, 31)
                .mapToObj(r -> new RowError(r, List.of("同一个问题"))).toList();
        ErrorGroup g = ImportErrorReport.group(errors).get(0);
        assertEquals(30, g.getCount());
        assertEquals("2、3、4、5、6、7、8、9、10、11\u00A0…", g.getRowsText());
        assertEquals("2、3", ImportErrorReport.group(errors.subList(0, 2)).get(0).getRowsText());
    }

    @Test
    void reportAddsIssueColumnOnErrorRowsOnly() throws IOException {
        byte[] original = workbook(sheet -> {
            row(sheet, 1, "单选");
            row(sheet, 2, "论述");
            row(sheet, 3, "判断");
        });
        Report report = ImportErrorReport.build(original,
                List.of(new RowError(3, List.of("题型只能是单选、多选、判断、填空、简答", "请填写题干"))), "Python题目.xlsx");

        assertEquals("Python题目-错误报告.xlsx", report.getFileName());
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(report.getContent()))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(ImportErrorReport.ISSUE_HEADER, sheet.getRow(0).getCell(ISSUE_COL).getStringCellValue());
            assertNull(sheet.getRow(1).getCell(ISSUE_COL), "合格的行不写问题");
            assertEquals("题型只能是单选、多选、判断、填空、简答；请填写题干",
                    sheet.getRow(2).getCell(ISSUE_COL).getStringCellValue());
            assertEquals("单选", sheet.getRow(1).getCell(0).getStringCellValue(), "原有内容保持不变");
        }
    }

    @Test
    void reuploadedReportDropsStaleIssues() throws IOException {
        byte[] original = workbook(sheet -> {
            row(sheet, 1, "单选").createCell(ISSUE_COL).setCellValue("上次的问题，已经改好了");
            row(sheet, 2, "论述").createCell(ISSUE_COL).setCellValue("上次的问题");
        });
        Report report = ImportErrorReport.build(original,
                List.of(new RowError(3, List.of("这次的问题"))), "Python题目-错误报告.xlsx");

        assertEquals("Python题目-错误报告.xlsx", report.getFileName(), "后缀不叠加");
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(report.getContent()))) {
            Sheet sheet = wb.getSheetAt(0);
            assertNull(sheet.getRow(1).getCell(ISSUE_COL));
            assertEquals("这次的问题", sheet.getRow(2).getCell(ISSUE_COL).getStringCellValue());
        }
    }

    @Test
    void reportNameHandlesPathsAndMissingNames() {
        assertEquals("题目-错误报告.xlsx", ImportErrorReport.reportName(null, true));
        assertEquals("a-错误报告.xls", ImportErrorReport.reportName("C:\\Users\\t\\a.xls", false));
    }

    @Test
    void reportIsReadableByImportHeaderCheck() throws IOException {
        // 报告多出的“问题”列在第 13 列，导入只认前 12 列的表头
        byte[] original = workbook(sheet -> row(sheet, 1, "单选"));
        Report report = ImportErrorReport.build(original, List.of(new RowError(2, List.of("x"))), "a.xlsx");
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(report.getContent()))) {
            Row header = wb.getSheetAt(0).getRow(0);
            List<String> first12 = new ArrayList<>();
            for (int c = 0; c < ISSUE_COL; c++) {
                first12.add(header.getCell(c).getStringCellValue());
            }
            assertEquals(QuestionRowParser.HEADERS, first12);
            assertTrue(header.getLastCellNum() > ISSUE_COL);
        }
    }

    // ---------- 构造测试用的 Excel ----------

    private interface SheetFiller {
        void fill(Sheet sheet);
    }

    private static byte[] workbook(SheetFiller filler) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("题目");
            Row header = sheet.createRow(0);
            for (int c = 0; c < QuestionRowParser.HEADERS.size(); c++) {
                header.createCell(c).setCellValue(QuestionRowParser.HEADERS.get(c));
            }
            filler.fill(sheet);
            wb.write(out);
            return out.toByteArray();
        }
    }

    private static Row row(Sheet sheet, int index, String type) {
        Row row = sheet.createRow(index);
        row.createCell(0).setCellValue(type);
        return row;
    }
}
