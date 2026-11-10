package com.blaise.practice.controller;

import com.blaise.practice.dao.AiCallLogDao;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.Practice;
import com.blaise.practice.model.LoginUser;
import com.blaise.practice.model.Role;
import com.blaise.practice.service.AiQuestionService;
import com.blaise.practice.service.AiService;
import com.blaise.practice.service.AnswerService;
import com.blaise.practice.service.CourseService;
import com.blaise.practice.service.ShortAnswerService;
import com.blaise.practice.service.UserService;
import com.blaise.practice.service.WrongBookService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * 根路径跳到当前角色的首页。首页只放各角色最常用的入口和待办：
 * 学生是今天要做的事（待复习的错题、进行中的练习）、薄弱知识点和最近一次成绩；教师是待复核的简答题、待审核的 AI 题和自己的课程；管理员是账号、课程和今天的 AI 调用量。
 */
@WebServlet(urlPatterns = {"", "/admin/home", "/teacher/home", "/student/home"})
public class HomeServlet extends HttpServlet {

    /** 首页最多列几个薄弱知识点。 */
    private static final int WEAK_KP_LIMIT = 3;

    private final CourseService courseService = new CourseService();
    private final AnswerService answerService = new AnswerService();
    private final WrongBookService wrongBookService = new WrongBookService();
    private final ShortAnswerService shortAnswerService = new ShortAnswerService();
    private final AiQuestionService aiQuestionService = new AiQuestionService();
    private final UserService userService = new UserService();
    private final AiService aiService = new AiService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        LoginUser user = WebUtil.currentUser(req);
        if ("".equals(req.getServletPath()) || "/".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + user.getRole().homePath());
            return;
        }
        try {
            if (user.getRole() == Role.TEACHER) {
                req.setAttribute("courses", courseService.listByTeacher(user.getId()));
                req.setAttribute("reviews", shortAnswerService.overview(user.getId()));
                req.setAttribute("aiPending", aiQuestionService.adoption(user.getId()).pending());
            } else if (user.getRole() == Role.STUDENT) {
                req.setAttribute("openPractices", answerService.openPractices(user.getId()));
                req.setAttribute("reviewDue", wrongBookService.dueCount(user.getId()));
                req.setAttribute("weakKps", wrongBookService.weakest(user.getId(), WEAK_KP_LIMIT));
                // 最近交过卷的一次练习：列表里已截止的按截止时间从近到远排
                req.setAttribute("lastResult", answerService.practices(user.getId(), null).stream()
                        .filter(Practice::isMySubmitted)
                        .max(Comparator.comparing(Practice::getEndAt))
                        .orElse(null));
            } else {
                List<Course> courses = courseService.listAll();
                req.setAttribute("teacherCount", userService.list(Role.TEACHER, null, 1).getTotal());
                req.setAttribute("studentCount", userService.list(Role.STUDENT, null, 1).getTotal());
                req.setAttribute("courseCount", courses.size());
                req.setAttribute("noTeacherCount", courses.stream().filter(c -> c.getTeacherId() == null).count());
                int calls = 0, failed = 0;
                for (AiCallLogDao.FeatureStat s : aiService.statsSince(LocalDate.now().atStartOfDay())) {
                    calls += s.getCalls();
                    failed += s.getFailed();
                }
                req.setAttribute("aiCallsToday", calls);
                req.setAttribute("aiFailedToday", failed);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        WebUtil.forward(req, resp, "home");
    }
}
