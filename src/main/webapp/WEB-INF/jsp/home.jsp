<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="user" value="${sessionScope.loginUser}"/>
<jsp:useBean id="now" class="java.util.Date"/>
<fmt:setLocale value="zh_CN"/>
<ui:app title="首页" active="home">
    <%-- 标题就是日期，像作业本页眉；不写问候语 --%>
    <header class="page-header">
        <h1><fmt:formatDate value="${now}" pattern="M 月 d 日 EEEE"/></h1>
    </header>

    <c:choose>
        <c:when test="${user.role == 'STUDENT'}">
            <div class="grid-2">
                <section class="panel" aria-labelledby="todo-title">
                    <div class="panel-header">
                        <h2 id="todo-title">今日待办</h2>
                        <a class="btn btn-ghost btn-sm" href="${ctx}/student/practices">全部练习<ui:icon name="chevron-right" cls="icon-sm"/></a>
                    </div>
                    <c:choose>
                        <c:when test="${reviewDue == 0 && empty openPractices}">
                            <div class="empty">
                                <ui:icon name="circle-check"/>
                                <strong>今日无待办</strong>
                                <p>进行中的练习和到期的错题复习将在此列出。</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <ul class="link-list">
                                <c:if test="${reviewDue > 0}">
                                    <li>
                                        <a class="link-item" href="${ctx}/student/review">
                                            <ui:icon name="calendar-clock"/>
                                            <span class="link-item-text"><span>今日复习</span></span>
                                            <span class="link-item-count">${reviewDue}<small>道</small></span>
                                            <ui:icon name="chevron-right" cls="icon-sm"/>
                                        </a>
                                    </li>
                                </c:if>
                                <c:forEach var="p" items="${openPractices}">
                                    <li>
                                        <c:choose>
                                            <c:when test="${p.myStatus == 'IN_PROGRESS'}">
                                                <a class="link-item" href="${ctx}/student/practices/answer?id=${p.id}">
                                                    <ui:icon name="clipboard-list"/>
                                                    <span class="link-item-text">
                                                        <span><c:out value="${p.title}"/></span>
                                                        <span class="cell-sub"><c:out value="${p.courseName}"/> · ${p.questionCount} 题 · 截止 ${p.endAtText}</span>
                                                    </span>
                                                    <span class="chip chip-info">作答中</span>
                                                    <ui:icon name="chevron-right" cls="icon-sm"/>
                                                </a>
                                            </c:when>
                                            <c:otherwise>
                                                <%-- 开始作答要建作答记录，是 POST，所以这一行不是链接 --%>
                                                <div class="link-item is-static">
                                                    <ui:icon name="clipboard-list"/>
                                                    <span class="link-item-text">
                                                        <span><c:out value="${p.title}"/></span>
                                                        <span class="cell-sub"><c:out value="${p.courseName}"/> · ${p.questionCount} 题 · 截止 ${p.endAtText}</span>
                                                    </span>
                                                    <form method="post" action="${ctx}/student/practices/start"><ui:csrf/>
                                                        <input type="hidden" name="id" value="${p.id}">
                                                        <button class="btn btn-primary btn-sm" type="submit">开始作答</button>
                                                    </form>
                                                </div>
                                            </c:otherwise>
                                        </c:choose>
                                    </li>
                                </c:forEach>
                            </ul>
                        </c:otherwise>
                    </c:choose>
                </section>
                <section class="panel" aria-labelledby="weak-title">
                    <div class="panel-header">
                        <h2 id="weak-title">薄弱知识点</h2>
                        <a class="btn btn-ghost btn-sm" href="${ctx}/student/mastery">掌握度<ui:icon name="chevron-right" cls="icon-sm"/></a>
                    </div>
                    <c:choose>
                        <c:when test="${empty weakKps}">
                            <div class="empty">
                                <ui:icon name="gauge"/>
                                <strong>暂无薄弱知识点</strong>
                                <p>掌握度低于 60% 的知识点将在此列出。</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <ul class="link-list">
                                <c:forEach var="w" items="${weakKps}">
                                    <li>
                                        <a class="link-item" href="${ctx}/student/mastery?courseId=${w.course.id}">
                                            <span class="link-item-text">
                                                <span><c:out value="${w.mastery.kp.fullName}"/></span>
                                                <span class="cell-sub"><c:out value="${w.course.name}"/></span>
                                            </span>
                                            <span class="meter" role="img" aria-label="掌握度 ${w.mastery.percent}%">
                                                <span class="meter-track"><span class="meter-bar" style="width: ${w.mastery.percent}%"></span></span>
                                                <span class="num">${w.mastery.percent}%</span>
                                            </span>
                                            <ui:icon name="chevron-right" cls="icon-sm"/>
                                        </a>
                                    </li>
                                </c:forEach>
                            </ul>
                        </c:otherwise>
                    </c:choose>
                    <c:if test="${not empty lastResult}">
                        <c:url var="resultUrl" value="/student/practices/result"><c:param name="id" value="${lastResult.id}"/></c:url>
                        <div class="panel-foot">
                            <a class="btn btn-ghost btn-sm btn-flush" href="${resultUrl}">
                                最近成绩 · <c:out value="${lastResult.title}"/>
                                <c:if test="${not empty lastResult.myScoreHint}"> · <span class="num">${lastResult.myScoreHint}</span></c:if>
                                <ui:icon name="chevron-right" cls="icon-sm"/>
                            </a>
                        </div>
                    </c:if>
                </section>
            </div>
        </c:when>
        <c:when test="${user.role == 'TEACHER'}">
            <div class="grid-2">
                <section class="panel">
                    <div class="panel-header"><h2>待处理</h2></div>
                    <c:set var="showAi" value="${applicationScope.aiEnabled && aiPending > 0}"/>
                    <c:choose>
                        <c:when test="${empty reviews && not showAi}">
                            <div class="empty">
                                <ui:icon name="inbox"/>
                                <strong>暂无待处理事项</strong>
                                <p>待复核的简答题<c:if test="${applicationScope.aiEnabled}">与待审核的 AI 题目</c:if>将在此列出。</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <ul class="link-list">
                                <c:forEach var="r" items="${reviews}">
                                    <li>
                                        <a class="link-item" href="${ctx}/teacher/grading/practice?id=${r.practiceId}">
                                            <ui:icon name="file-check"/>
                                            <span class="link-item-text">
                                                <span><c:out value="${r.title}"/></span>
                                                <span class="cell-sub">简答题复核 · <c:out value="${r.courseName}"/></span>
                                            </span>
                                            <span class="link-item-count">${r.answers}<small>份</small></span>
                                            <ui:icon name="chevron-right" cls="icon-sm"/>
                                        </a>
                                    </li>
                                </c:forEach>
                                <c:if test="${showAi}">
                                    <li>
                                        <a class="link-item" href="${ctx}/teacher/ai">
                                            <ui:icon name="bot"/>
                                            <span class="link-item-text">
                                                <span>AI 出题审核</span>
                                            </span>
                                            <span class="link-item-count">${aiPending}<small>道</small></span>
                                            <ui:icon name="chevron-right" cls="icon-sm"/>
                                        </a>
                                    </li>
                                </c:if>
                            </ul>
                        </c:otherwise>
                    </c:choose>
                </section>
                <section class="panel">
                    <div class="panel-header">
                        <h2>我的课程</h2>
                        <c:if test="${not empty courses}">
                            <a class="btn btn-secondary btn-sm" href="${ctx}/teacher/questions/new"><ui:icon name="plus" cls="icon-sm"/>新建题目</a>
                        </c:if>
                    </div>
                    <c:choose>
                        <c:when test="${empty courses}">
                            <div class="empty">
                                <ui:icon name="library-big"/>
                                <strong>尚未分配任教课程</strong>
                                <p>请联系管理员指定任课课程。</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap">
                                <table class="table">
                                    <thead><tr><th class="col-title">课程</th><th class="num">选课学生</th><th class="num">知识点</th><th class="num">题目</th></tr></thead>
                                    <tbody>
                                    <c:forEach var="c" items="${courses}">
                                        <tr>
                                            <td class="col-title"><a href="${ctx}/teacher/questions?courseId=${c.id}"><c:out value="${c.name}"/></a></td>
                                            <td class="num">${c.studentCount}</td>
                                            <td class="num">${c.kpCount}</td>
                                            <td class="num">${c.questionCount}</td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
            </div>
        </c:when>
        <c:otherwise>
            <div class="grid-2">
                <section class="panel">
                    <div class="panel-header"><h2>账号与课程</h2></div>
                    <div class="stat-row">
                        <div class="stat"><span class="stat-label">教师</span><span class="stat-value">${teacherCount}<small>人</small></span></div>
                        <div class="stat"><span class="stat-label">学生</span><span class="stat-value">${studentCount}<small>人</small></span></div>
                        <div class="stat"><span class="stat-label">课程</span><span class="stat-value">${courseCount}<small>门</small></span></div>
                    </div>
                    <c:if test="${noTeacherCount > 0}">
                        <p class="stat-note"><span class="chip chip-warn">${noTeacherCount} 门课程未指定任课教师</span></p>
                    </c:if>
                    <div class="panel-foot">
                        <a class="btn btn-secondary btn-sm" href="${ctx}/admin/users"><ui:icon name="users" cls="icon-sm"/>用户管理</a>
                        <a class="btn btn-secondary btn-sm" href="${ctx}/admin/courses"><ui:icon name="book-open" cls="icon-sm"/>课程管理</a>
                    </div>
                </section>
                <section class="panel">
                    <div class="panel-header">
                        <h2>今日 AI 调用</h2>
                        <c:if test="${not applicationScope.aiEnabled}"><span class="chip chip-off">AI 已关闭</span></c:if>
                    </div>
                    <div class="stat-row">
                        <div class="stat"><span class="stat-label">调用</span><span class="stat-value">${aiCallsToday}<small>次</small></span></div>
                        <div class="stat"><span class="stat-label">失败</span><span class="stat-value">${aiFailedToday}<small>次</small></span></div>
                    </div>
                    <div class="panel-foot">
                        <a class="btn btn-secondary btn-sm" href="${ctx}/admin/ai"><ui:icon name="activity" cls="icon-sm"/>查看调用统计</a>
                    </div>
                </section>
            </div>
        </c:otherwise>
    </c:choose>
</ui:app>
