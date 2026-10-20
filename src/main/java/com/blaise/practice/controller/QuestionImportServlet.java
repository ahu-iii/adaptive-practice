package com.blaise.practice.controller;

import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.QuestionImportService;
import com.blaise.practice.service.QuestionImportService.ImportResult;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Locale;

/** 教师：Excel 批量导入题目、下载导入模板。 */
@WebServlet(urlPatterns = {"/teacher/questions/import", "/teacher/questions/template"})
@MultipartConfig(maxFileSize = QuestionImportServlet.MAX_FILE_BYTES, maxRequestSize = QuestionImportServlet.MAX_FILE_BYTES + 64 * 1024)
public class QuestionImportServlet extends HttpServlet {

    static final long MAX_FILE_BYTES = 2 * 1024 * 1024;

    private final CourseService courseService = new CourseService();
    private final QuestionImportService importService = new QuestionImportService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/teacher/questions/template".equals(req.getServletPath())) {
            String filename = URLEncoder.encode("题目导入模板.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
            resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            resp.setHeader("Content-Disposition", "attachment; filename=\"template.xlsx\"; filename*=UTF-8''" + filename);
            importService.writeTemplate(resp.getOutputStream());
            return;
        }
        showPage(req, resp, WebUtil.paramLong(req, "courseId"), null, null);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!"/teacher/questions/import".equals(req.getServletPath())) {
            throw new BizException(405, "请求方式不对");
        }
        long teacherId = WebUtil.currentUser(req).getId();
        Long courseId = WebUtil.paramLong(req, "courseId");
        try {
            if (courseId == null) {
                throw new BizException("请选择要导入到哪门课");
            }
            Part file = filePart(req);
            ImportResult result;
            try (InputStream in = file.getInputStream()) {
                result = importService.importExcel(in, courseId, teacherId);
            }
            if (!result.isOk()) {
                showPage(req, resp, courseId, result, null);
                return;
            }
            if (result.getImported() == 0) {
                WebUtil.flash(req, "info", "没有导入新题：文件里的 " + result.getDuplicates() + " 道题都和题库里已有的题重复");
            } else {
                WebUtil.flash(req, "success", "已导入 " + result.getImported() + " 道题"
                        + (result.getDuplicates() > 0 ? "，跳过 " + result.getDuplicates() + " 道重复题" : ""));
            }
            WebUtil.redirect(req, resp, "/teacher/questions?courseId=" + courseId);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            showPage(req, resp, courseId, null, e.getMessage());
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private static Part filePart(HttpServletRequest req) throws IOException, ServletException {
        Part file;
        try {
            file = req.getPart("file");
        } catch (IllegalStateException e) {
            // 超过 @MultipartConfig 的大小限制
            throw new BizException("文件不能超过 " + MAX_FILE_BYTES / 1024 / 1024 + " MB");
        }
        if (file == null || file.getSize() == 0) {
            throw new BizException("请选择要导入的 Excel 文件");
        }
        String name = file.getSubmittedFileName() == null ? "" : file.getSubmittedFileName().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".xlsx") && !name.endsWith(".xls")) {
            throw new BizException("只支持 Excel 文件（.xlsx 或 .xls），请用模板填写后上传");
        }
        return file;
    }

    private void showPage(HttpServletRequest req, HttpServletResponse resp, Long courseId, ImportResult result,
                          String error) throws ServletException, IOException {
        try {
            req.setAttribute("courses", courseService.listByTeacher(WebUtil.currentUser(req).getId()));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.setAttribute("courseId", courseId);
        req.setAttribute("result", result);
        req.setAttribute("error", error);
        WebUtil.forward(req, resp, "teacher/question-import");
    }
}
