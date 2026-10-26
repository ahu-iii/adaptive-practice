package com.blaise.practice.controller;

import com.blaise.practice.service.AnswerService;
import com.blaise.practice.service.BizException;
import com.blaise.practice.util.JsonUtil;
import com.blaise.practice.util.WebUtil;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学生：练习列表、开始作答、作答页、自动保存（AJAX）。交卷与判分在下一块实现。
 */
@WebServlet(urlPatterns = {"/student/practices", "/student/practices/start", "/student/practices/answer",
        "/student/practices/save"})
public class StudentPracticeServlet extends HttpServlet {

    static final String LIST_PATH = "/student/practices";
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final AnswerService answerService = new AnswerService();

    static String answerPath(long practiceId) {
        return "/student/practices/answer?id=" + practiceId;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long studentId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case LIST_PATH -> {
                    Long courseId = WebUtil.paramLong(req, "courseId");
                    req.setAttribute("courses", answerService.courses(studentId));
                    req.setAttribute("practices", answerService.practices(studentId, courseId));
                    req.setAttribute("courseId", courseId);
                    WebUtil.forward(req, resp, "student/practices");
                }
                case "/student/practices/answer" -> answer(req, resp, studentId);
                default -> throw new BizException(405, "请求方式不对");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long studentId = WebUtil.currentUser(req).getId();
        try {
            switch (req.getServletPath()) {
                case "/student/practices/start" -> {
                    long id = WebUtil.requireLong(req, "id");
                    if (PracticeServlet.act(req, () -> answerService.start(id, studentId), null)) {
                        WebUtil.redirect(req, resp, answerPath(id));
                    } else {
                        WebUtil.redirect(req, resp, LIST_PATH);
                    }
                }
                case "/student/practices/save" -> save(req, resp, studentId);
                default -> doGet(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    /** 还没开始、已经交卷这类情况不显示错误页，回到列表给一句提示。 */
    private void answer(HttpServletRequest req, HttpServletResponse resp, long studentId)
            throws SQLException, ServletException, IOException {
        long id = WebUtil.requireLong(req, "id");
        AnswerService.Sheet sheet;
        try {
            sheet = answerService.sheet(id, studentId);
        } catch (BizException e) {
            if (e.getHttpStatus() != 400) {
                throw e;
            }
            WebUtil.flash(req, "info", e.getMessage());
            WebUtil.redirect(req, resp, LIST_PATH);
            return;
        }
        req.setAttribute("sheet", sheet);
        req.setAttribute("p", sheet.getPractice());
        WebUtil.forward(req, resp, "student/answer");
    }

    /**
     * 自动保存。请求体是 JSON：{"id": 练习 id, "answers": {"题目 id": "A" 或 ["A","C"] 或 null}}。
     * 学生 id 取自 Session，请求体里只有练习和题目。
     */
    private void save(HttpServletRequest req, HttpServletResponse resp, long studentId) throws SQLException, IOException {
        JsonObject body;
        try {
            body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            throw new BizException("请求格式不对，请刷新页面后重试");
        }
        long practiceId;
        Map<Long, List<String>> raw = new LinkedHashMap<>();
        try {
            practiceId = body.get("id").getAsLong();
            JsonObject answers = body.has("answers") ? body.getAsJsonObject("answers") : new JsonObject();
            for (Map.Entry<String, JsonElement> e : answers.entrySet()) {
                raw.put(Long.parseLong(e.getKey()), values(e.getValue()));
            }
        } catch (RuntimeException e) {
            throw new BizException("请求格式不对，请刷新页面后重试");
        }
        int saved = answerService.save(practiceId, studentId, raw);
        JsonUtil.ok(resp, Map.of("saved", saved, "savedAt", LocalTime.now().format(CLOCK)));
    }

    /** 一个值或一组值统一成列表；null 表示清空。 */
    private static List<String> values(JsonElement el) {
        List<String> list = new ArrayList<>();
        if (el == null || el.isJsonNull()) {
            return list;
        }
        if (el.isJsonArray()) {
            el.getAsJsonArray().forEach(v -> list.add(v.isJsonNull() ? "" : v.getAsString()));
        } else {
            list.add(el.getAsString());
        }
        return list;
    }
}
