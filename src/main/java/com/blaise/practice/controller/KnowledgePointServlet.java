package com.blaise.practice.controller;

import com.blaise.practice.model.Course;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.service.BizException;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.KnowledgePointService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/** 教师：维护某门课的知识点树。写操作都是表单 POST，完成后重定向回列表（PRG）。 */
@WebServlet(urlPatterns = {"/teacher/knowledge-points", "/teacher/knowledge-points/add",
        "/teacher/knowledge-points/rename", "/teacher/knowledge-points/move", "/teacher/knowledge-points/delete"})
public class KnowledgePointServlet extends HttpServlet {

    private final CourseService courseService = new CourseService();
    private final KnowledgePointService kpService = new KnowledgePointService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!"/teacher/knowledge-points".equals(req.getServletPath())) {
            throw new BizException(405, "请求方式不对");
        }
        long teacherId = WebUtil.currentUser(req).getId();
        try {
            Course course = courseService.requireOwned(WebUtil.requireLong(req, "courseId"), teacherId);
            req.setAttribute("course", course);
            req.setAttribute("courses", courseService.listByTeacher(teacherId));
            req.setAttribute("tree", kpService.tree(course.getId()));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        WebUtil.forward(req, resp, "teacher/knowledge-points");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        long teacherId = WebUtil.currentUser(req).getId();
        long courseId;
        String anchor = "";
        try {
            switch (req.getServletPath()) {
                case "/teacher/knowledge-points/add" -> {
                    courseId = WebUtil.requireLong(req, "courseId");
                    try {
                        long id = kpService.add(teacherId, courseId, WebUtil.paramLong(req, "parentId"),
                                req.getParameter("name"));
                        WebUtil.flash(req, "success", "已添加知识点“" + req.getParameter("name").trim() + "”");
                        anchor = "#kp-" + id;
                    } catch (BizException e) {
                        flashError(req, e);
                    }
                }
                case "/teacher/knowledge-points/rename" -> {
                    KnowledgePoint kp = kpService.requireOwned(WebUtil.requireLong(req, "id"), teacherId);
                    courseId = kp.getCourseId();
                    anchor = "#kp-" + kp.getId();
                    try {
                        kpService.rename(teacherId, kp.getId(), req.getParameter("name"));
                        WebUtil.flash(req, "success", "已将“" + kp.getName() + "”重命名为“"
                                + req.getParameter("name").trim() + "”");
                    } catch (BizException e) {
                        flashError(req, e);
                    }
                }
                case "/teacher/knowledge-points/move" -> {
                    KnowledgePoint kp = kpService.move(teacherId, WebUtil.requireLong(req, "id"),
                            "up".equals(req.getParameter("dir")));
                    courseId = kp.getCourseId();
                    anchor = "#kp-" + kp.getId();
                }
                case "/teacher/knowledge-points/delete" -> {
                    KnowledgePoint kp = kpService.requireOwned(WebUtil.requireLong(req, "id"), teacherId);
                    courseId = kp.getCourseId();
                    try {
                        kpService.delete(teacherId, kp.getId());
                        WebUtil.flash(req, "success", "已删除知识点“" + kp.getName() + "”");
                    } catch (BizException e) {
                        flashError(req, e);
                        anchor = "#kp-" + kp.getId();
                    }
                }
                default -> throw BizException.notFound("页面不存在");
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        WebUtil.redirect(req, resp, "/teacher/knowledge-points?courseId=" + courseId + anchor);
    }

    /** 普通业务错误（重名、还有题目等）在列表页上方提示；越权、找不到仍走错误页。 */
    private static void flashError(HttpServletRequest req, BizException e) {
        if (e.getHttpStatus() != 400) {
            throw e;
        }
        WebUtil.flash(req, "error", e.getMessage());
    }
}
