package com.blaise.practice.controller;

import com.blaise.practice.ai.AiConfig;
import com.blaise.practice.model.Role;
import com.blaise.practice.service.AiService;
import com.blaise.practice.util.WebUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * 管理员：AI 调用统计（spec §9）。数据全部来自 ai_call_log：今天和最近 7 天按功能的调用量、成功率、Token、耗时，
 * 今天用得最多的用户，最近的失败原因；另外列出当前的 AI 配置（不显示密钥）。AI 关掉时也能看历史记录。
 */
@WebServlet("/admin/ai")
public class AdminAiServlet extends HttpServlet {

    private final AiService aiService = new AiService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            LocalDate today = LocalDate.now();
            req.setAttribute("today", aiService.statsSince(today.atStartOfDay()));
            req.setAttribute("week", aiService.statsSince(today.minusDays(6).atStartOfDay()));
            req.setAttribute("topUsers", aiService.topUsersSince(today.atStartOfDay()));
            req.setAttribute("failures", aiService.recentFailures());
            req.setAttribute("model", AiConfig.model());
            req.setAttribute("mock", AiConfig.mock());
            req.setAttribute("baseUrl", AiConfig.mock() ? "—" : AiConfig.baseUrl());
            req.setAttribute("keySet", AiConfig.apiKey() != null);
            req.setAttribute("quotaStudent", AiConfig.dailyQuota(Role.STUDENT));
            req.setAttribute("quotaTeacher", AiConfig.dailyQuota(Role.TEACHER));
            req.setAttribute("autoAnalyze", AiConfig.autoAnalyze());
            WebUtil.forward(req, resp, "admin/ai");
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }
}
