package com.blaise.practice.service;

import com.blaise.practice.dao.KnowledgePointDao;
import com.blaise.practice.dao.QuestionDao;
import com.blaise.practice.model.Question;
import com.blaise.practice.util.TxManager;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Excel 批量导入题目。规则：
 * <ul>
 *     <li>只要有一行不合格，整份文件都不导入。页面按问题归类汇总，逐行明细只列前 {@value #PREVIEW_ROWS} 行，
 *         完整内容在错误报告里（原文件加一列“问题”，见 {@link ImportErrorReport}），改好后重新上传；</li>
 *     <li>和课程里已有题目（或文件里前面的行）题型、题干相同的，算重复题，跳过不报错；</li>
 *     <li>合格的题目在一个事务里写入，状态为“已启用”，来源为“Excel 导入”。</li>
 * </ul>
 */
public class QuestionImportService {

    public static final int MAX_ROWS = 1000;
    /** 页面上逐行明细最多列多少行，再多就看错误报告。 */
    public static final int PREVIEW_ROWS = 20;

    private static final Logger LOG = Logger.getLogger(QuestionImportService.class.getName());

    private final QuestionDao questionDao = new QuestionDao();
    private final KnowledgePointDao kpDao = new KnowledgePointDao();
    private final CourseService courseService = new CourseService();

    /** 某一行的问题，rowNum 是 Excel 里看到的行号（从 1 开始）。 */
    public record RowError(int rowNum, List<String> messages) {
        /** JSP 的 EL 不认 record 访问器，提供 getter。 */
        public int getRowNum() {
            return rowNum;
        }

        public List<String> getMessages() {
            return messages;
        }
    }

    public static class ImportResult {
        private int imported;
        private int duplicates;
        private final List<RowError> errors = new ArrayList<>();
        private ImportErrorReport.Report report;

        public int getImported() {
            return imported;
        }

        public int getDuplicates() {
            return duplicates;
        }

        public List<RowError> getErrors() {
            return errors;
        }

        public boolean isOk() {
            return errors.isEmpty();
        }

        /** 按问题内容归类，影响行数多的在前。 */
        public List<ImportErrorReport.ErrorGroup> getGroups() {
            return ImportErrorReport.group(errors);
        }

        /** 页面上逐行列出的前几行。 */
        public List<RowError> getPreview() {
            return errors.subList(0, Math.min(PREVIEW_ROWS, errors.size()));
        }

        /** 没在页面上列出、只在错误报告里的行数。 */
        public int getHiddenRows() {
            return Math.max(0, errors.size() - PREVIEW_ROWS);
        }

        /** 错误报告；生成失败时为 null，页面上就不显示下载按钮。 */
        public ImportErrorReport.Report getReport() {
            return report;
        }
    }

    /**
     * @param data     上传的文件内容（已限制大小）。要读两遍：先校验，出错时再在原文件上生成错误报告
     * @param fileName 上传时的文件名，用来给错误报告命名
     */
    public ImportResult importExcel(byte[] data, String fileName, long courseId, long teacherId) throws SQLException {
        courseService.requireOwned(courseId, teacherId);
        KpResolver kps = new KpResolver(kpDao.findByCourse(courseId));
        Set<String> seen = new HashSet<>(questionDao.findDedupKeys(courseId));

        ImportResult result = new ImportResult();
        List<Question> toInsert = new ArrayList<>();
        try (Workbook wb = open(new ByteArrayInputStream(data))) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();

            checkHeader(cells(sheet.getRow(sheet.getFirstRowNum()), formatter, evaluator));
            int dataRows = 0;
            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                List<String> cells = cells(sheet.getRow(r), formatter, evaluator);
                if (QuestionRowParser.isBlankRow(cells)) {
                    continue;
                }
                if (++dataRows > MAX_ROWS) {
                    throw new BizException("一次最多导入 " + MAX_ROWS + " 道题，请把文件拆开分批导入");
                }
                List<String> messages = new ArrayList<>();
                Question q = QuestionRowParser.parse(cells, courseId, kps, messages);
                if (!messages.isEmpty()) {
                    result.errors.add(new RowError(r + 1, messages));
                    continue;
                }
                if (!seen.add(QuestionDao.dedupKey(q.getType(), q.getStem()))) {
                    result.duplicates++;
                    continue;
                }
                q.setCreatedBy(teacherId);
                toInsert.add(q);
            }
            if (dataRows == 0) {
                throw new BizException("文件里没有题目。请在模板第一个工作表的表头下面逐行填写");
            }
        } catch (IOException e) {
            throw new BizException("文件读取失败，请重新上传");
        }

        if (!result.isOk()) {
            try {
                result.report = ImportErrorReport.build(data, result.errors, fileName);
            } catch (IOException | RuntimeException e) {
                // 报告只是辅助，生成失败不影响页面上的错误清单
                LOG.log(Level.WARNING, "生成导入错误报告失败", e);
            }
            return result;
        }
        TxManager.inTx(() -> {
            for (Question q : toInsert) {
                questionDao.insert(q);
            }
            return null;
        });
        result.imported = toInsert.size();
        return result;
    }

    /** 导入模板：第一个工作表填题目，后面附示例和填写说明。 */
    public void writeTemplate(OutputStream out) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CellStyle headerStyle = wb.createCellStyle();
            var bold = wb.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);

            Sheet questions = wb.createSheet("题目");
            writeHeader(questions, headerStyle);

            Sheet examples = wb.createSheet("示例");
            writeHeader(examples, headerStyle);
            String[][] rows = {
                    {"单选", "Servlet 生命周期", "易", "Servlet 的 init() 方法默认在什么时候被调用？",
                            "每次请求到来时", "第一次被请求时", "Tomcat 关闭时", "每次 Session 创建时", "", "",
                            "B", "默认第一次请求时实例化并调用 init()。"},
                    {"多选", "Filter 与 Listener", "中", "下面哪些是 Filter 的典型用途？",
                            "统一设置字符编码", "登录校验", "渲染 JSP 页面", "统一异常处理", "", "",
                            "A,B,D", "渲染页面是 Servlet/JSP 的职责。"},
                    {"判断", "PreparedStatement 与 SQL 注入", "易", "使用 PreparedStatement 并用 ? 传参，可以防止 SQL 注入。",
                            "", "", "", "", "", "", "对", ""},
                    {"填空", "Servlet 基础/Servlet 生命周期", "易", "Servlet 生命周期依次是 ____、service、____。",
                            "", "", "", "", "", "", "init|init()；destroy|destroy()", ""},
                    {"简答", "PreparedStatement 与 SQL 注入", "难", "简述拼接 SQL 字符串为什么会导致 SQL 注入。",
                            "", "", "", "", "", "", "用户输入被当作 SQL 语法解析；应使用参数化查询。", ""},
            };
            for (int i = 0; i < rows.length; i++) {
                Row row = examples.createRow(i + 1);
                for (int c = 0; c < rows[i].length; c++) {
                    row.createCell(c).setCellValue(rows[i][c]);
                }
            }

            Sheet help = wb.createSheet("填写说明");
            String[] lines = {
                    "只导入第一个工作表“题目”，不要改表头，从第 2 行开始每行一道题。",
                    "题型：单选、多选、判断、填空、简答。",
                    "知识点：写这门课里已有的知识点名称；有重名时写成“一级知识点/二级知识点”。",
                    "难度：1、2、3 或 易、中、难，不填默认为中。",
                    "选项：只有单选、多选需要，从选项A开始连续填写，最少 2 个，最多 6 个。",
                    "答案：单选填一个字母（B）；多选填多个字母（A,C 或 AC）；判断填 对 或 错；",
                    "      填空每个空之间用分号隔开，同一个空有多个可接受答案时用竖线隔开，例如 init|init()；destroy；",
                    "      简答填参考答案，教师复核时对照使用。",
                    "有任何一行不合格时整份文件都不会导入，页面会列出每一行的问题；改好后重新上传即可。",
                    "和课程里已有题目题型、题干都相同的行会被当作重复题跳过。",
                    "一次最多导入 " + MAX_ROWS + " 道题。",
            };
            for (int i = 0; i < lines.length; i++) {
                help.createRow(i).createCell(0).setCellValue(lines[i]);
            }
            help.setColumnWidth(0, 100 * 256);

            wb.write(out);
        }
    }

    private static void writeHeader(Sheet sheet, CellStyle style) {
        Row header = sheet.createRow(0);
        for (int c = 0; c < QuestionRowParser.HEADERS.size(); c++) {
            Cell cell = header.createCell(c);
            cell.setCellValue(QuestionRowParser.HEADERS.get(c));
            cell.setCellStyle(style);
            sheet.setColumnWidth(c, (c == 3 ? 48 : c >= 4 && c <= 9 ? 18 : c == 11 ? 36 : 14) * 256);
        }
        sheet.createFreezePane(0, 1);
    }

    private static Workbook open(InputStream in) {
        try {
            return WorkbookFactory.create(in);
        } catch (Exception e) {
            // 不是 Excel、文件损坏、加了密码等，POI 抛出的异常类型很多，统一给出同一个提示
            throw new BizException("无法读取这个文件，请上传用模板填写的 Excel 文件（.xlsx）");
        }
    }

    private static void checkHeader(List<String> header) {
        for (int c = 0; c < QuestionRowParser.HEADERS.size(); c++) {
            String actual = c < header.size() ? header.get(c).replace(" ", "") : "";
            if (!QuestionRowParser.HEADERS.get(c).equals(actual)) {
                throw new BizException("第 1 行的表头和模板不一致（第 " + (c + 1) + " 列应为“"
                        + QuestionRowParser.HEADERS.get(c) + "”），请下载模板后在模板里填写");
            }
        }
    }

    private static List<String> cells(Row row, DataFormatter formatter, FormulaEvaluator evaluator) {
        List<String> cells = new ArrayList<>();
        if (row == null) {
            return cells;
        }
        for (int c = 0; c < QuestionRowParser.HEADERS.size(); c++) {
            Cell cell = row.getCell(c);
            cells.add(cell == null ? "" : formatter.formatCellValue(cell, evaluator).trim());
        }
        return cells;
    }
}
