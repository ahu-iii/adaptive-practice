package com.blaise.practice.service;

import com.blaise.practice.dao.CourseDao;
import com.blaise.practice.dao.KnowledgePointDao;
import com.blaise.practice.dao.StatsDao;
import com.blaise.practice.dao.StatsDao.PracticeStat;
import com.blaise.practice.dao.StatsDao.QuestionStat;
import com.blaise.practice.dao.StatsDao.WrongStat;
import com.blaise.practice.model.ClassMastery;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.KpMastery;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 教师的统计与导出（spec §1、§9、§13）：按课程看练习正确率（含每题）、全班知识点掌握度、高频错题，导出 Excel。
 * 课程一律先过 {@link CourseService#requireOwned}，教师只能看、只能导出自己任教的课程。
 */
public class StatsService {

    /** 页面上的高频错题条数；导出时给全部。 */
    public static final int TOP_WRONG = 10;

    private final CourseService courseService = new CourseService();
    private final CourseDao courseDao = new CourseDao();
    private final KnowledgePointDao kpDao = new KnowledgePointDao();
    private final StatsDao statsDao = new StatsDao();
    private final WrongBookService wrongBookService = new WrongBookService();

    public CourseStats course(long courseId, long teacherId, boolean allWrong) throws SQLException {
        Course course = courseService.requireOwned(courseId, teacherId);
        List<PracticeStat> practices = statsDao.practiceStats(courseId);
        Map<Long, List<QuestionStat>> byPractice = statsDao.questionStats(courseId).stream()
                .collect(Collectors.groupingBy(QuestionStat::practiceId));
        for (PracticeStat p : practices) {
            p.questions().addAll(byPractice.getOrDefault(p.id(), List.of()));
        }
        List<Long> studentIds = courseDao.findStudentIds(courseId);
        return new CourseStats(course, studentIds.size(), practices, classMastery(courseId, studentIds),
                statsDao.wrongStats(courseId, allWrong ? null : TOP_WRONG));
    }

    /**
     * 全班知识点掌握度：每名选课学生按学生端同一套公式算出每个知识点的掌握度，再按知识点汇总（{@link ClassMastery}）。
     * 一名学生两次查询，一个班几十人没有问题；知识点的顺序和学生端掌握度页一致。
     */
    private List<ClassMastery> classMastery(long courseId, List<Long> studentIds) throws SQLException {
        List<KnowledgePoint> kps = kpDao.findByCourse(courseId);
        List<List<Integer>> percents = new ArrayList<>();
        kps.forEach(kp -> percents.add(new ArrayList<>()));
        for (long studentId : studentIds) {
            List<KpMastery> rows = wrongBookService.masteryOf(studentId, courseId, kps).getRows();
            for (int i = 0; i < rows.size(); i++) {
                percents.get(i).add(rows.get(i).getPercent());
            }
        }
        List<ClassMastery> result = new ArrayList<>();
        for (int i = 0; i < kps.size(); i++) {
            result.add(ClassMastery.of(kps.get(i), percents.get(i)));
        }
        return result;
    }

    // ---------- 导出 ----------

    /** 导出一门课的统计：练习正确率（先每份练习一行，下面接每题一行）、知识点掌握度、高频错题（全部）。 */
    public void writeExcel(CourseStats stats, OutputStream out) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Styles st = new Styles(wb);

            Sheet sheet = wb.createSheet("练习正确率");
            int r = 0;
            r = header(sheet, r, st, "练习", "状态", "截止时间", "题数", "满分", "选课人数", "交卷人数", "已出分人数",
                    "平均分", "答题正确率");
            for (PracticeStat p : stats.getPractices()) {
                Row row = sheet.createRow(r++);
                text(row, 0, p.title());
                text(row, 1, p.status().getLabel());
                text(row, 2, p.getEndAtText());
                number(row, 3, p.questionCount(), null);
                number(row, 4, p.fullScore(), st.score);
                number(row, 5, p.enrolled(), null);
                number(row, 6, p.submitted(), null);
                number(row, 7, p.graded(), null);
                number(row, 8, p.getAvgScore(), st.score);
                percent(row, 9, p.getAccuracyPercent(), st.percent);
            }
            r++;
            Row title = sheet.createRow(r++);
            text(title, 0, "每题正确率");
            title.getCell(0).setCellStyle(st.header);
            r = header(sheet, r, st, "练习", "题号", "题型", "知识点", "题干", "分值", "已判份数", "答对份数", "正确率", "平均得分");
            for (PracticeStat p : stats.getPractices()) {
                for (QuestionStat q : p.questions()) {
                    Row row = sheet.createRow(r++);
                    text(row, 0, p.title());
                    number(row, 1, q.seq(), null);
                    text(row, 2, q.question().getType().getLabel());
                    text(row, 3, q.question().getKpName());
                    text(row, 4, q.question().getStem());
                    number(row, 5, q.score(), st.score);
                    number(row, 6, q.judged(), null);
                    number(row, 7, q.correct(), null);
                    percent(row, 8, q.getAccuracyPercent(), st.percent);
                    number(row, 9, q.getAvgScore(), st.score);
                }
            }
            widths(sheet, 24, 10, 18, 22, 48, 8, 10, 10, 10, 10);

            sheet = wb.createSheet("知识点掌握度");
            r = header(sheet, 0, st, "一级知识点", "知识点", "选课人数", "作答过的学生", "平均掌握度", "状态", "薄弱人数");
            for (ClassMastery m : stats.getMastery()) {
                Row row = sheet.createRow(r++);
                text(row, 0, m.getKp().isTopLevel() ? m.getKp().getName() : "");
                text(row, 1, m.getKp().isTopLevel() ? "（含子知识点）" : m.getKp().getName());
                number(row, 2, m.getEnrolled(), null);
                number(row, 3, m.getAnswered(), null);
                percent(row, 4, m.getAverage(), st.percent);
                text(row, 5, m.getAverage() == null ? "还没人作答" : m.getLevelLabel());
                number(row, 6, m.getWeak(), null);
            }
            widths(sheet, 18, 24, 10, 14, 12, 12, 10);

            sheet = wb.createSheet("高频错题");
            r = header(sheet, 0, st, "排名", "题型", "难度", "知识点", "题干", "错过的学生", "累计错误次数", "仍在复习中");
            int rank = 1;
            for (WrongStat w : stats.getWrong()) {
                Row row = sheet.createRow(r++);
                number(row, 0, rank++, null);
                text(row, 1, w.type().getLabel());
                text(row, 2, w.getDifficultyLabel());
                text(row, 3, w.kpName());
                text(row, 4, w.stem());
                number(row, 5, w.students(), null);
                number(row, 6, w.wrongTimes(), null);
                number(row, 7, w.reviewing(), null);
            }
            widths(sheet, 8, 8, 8, 22, 60, 12, 14, 12);

            wb.write(out);
        }
    }

    private static int header(Sheet sheet, int rowIndex, Styles st, String... titles) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < titles.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(titles[i]);
            cell.setCellStyle(st.header);
        }
        return rowIndex + 1;
    }

    private static void text(Row row, int col, String value) {
        row.createCell(col).setCellValue(value == null ? "" : value);
    }

    /** 空值留空单元格，不写 0：“还没有出分”和“平均 0 分”不是一回事。 */
    private static void number(Row row, int col, Number value, CellStyle style) {
        Cell cell = row.createCell(col);
        if (value == null) {
            return;
        }
        cell.setCellValue(value instanceof BigDecimal d ? d.doubleValue() : value.doubleValue());
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    /** 百分比写成 0–1 的小数加百分比格式，Excel 里还能继续算。 */
    private static void percent(Row row, int col, Integer value, CellStyle style) {
        Cell cell = row.createCell(col);
        if (value != null) {
            cell.setCellValue(value / 100.0);
            cell.setCellStyle(style);
        }
    }

    private static void widths(Sheet sheet, int... chars) {
        for (int i = 0; i < chars.length; i++) {
            sheet.setColumnWidth(i, chars[i] * 256);
        }
        sheet.createFreezePane(0, 1);
    }

    private static final class Styles {
        final CellStyle header;
        final CellStyle percent;
        final CellStyle score;

        Styles(XSSFWorkbook wb) {
            header = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            header.setFont(bold);
            percent = wb.createCellStyle();
            percent.setDataFormat(wb.createDataFormat().getFormat("0%"));
            score = wb.createCellStyle();
            score.setDataFormat(wb.createDataFormat().getFormat("0.#"));
        }
    }

    /** 统计页 / 导出的内容。 */
    public static class CourseStats {
        private final Course course;
        private final int enrolled;
        private final List<PracticeStat> practices;
        private final List<ClassMastery> mastery;
        private final List<WrongStat> wrong;

        CourseStats(Course course, int enrolled, List<PracticeStat> practices, List<ClassMastery> mastery,
                    List<WrongStat> wrong) {
            this.course = course;
            this.enrolled = enrolled;
            this.practices = practices;
            this.mastery = mastery;
            this.wrong = wrong;
        }

        public Course getCourse() {
            return course;
        }

        public int getEnrolled() {
            return enrolled;
        }

        public List<PracticeStat> getPractices() {
            return practices;
        }

        public List<ClassMastery> getMastery() {
            return mastery;
        }

        /** 有没有任何学生作答过（全班掌握度表是否有内容）。 */
        public boolean isMasteryEmpty() {
            return mastery.stream().allMatch(m -> m.getAverage() == null);
        }

        public List<WrongStat> getWrong() {
            return wrong;
        }
    }
}
