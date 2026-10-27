<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="user" value="${sessionScope.loginUser}"/>
<jsp:useBean id="now" class="java.util.Date"/>
<fmt:setLocale value="zh_CN"/>
<ui:app title="首页" active="home">
    <header class="page-header">
        <div>
            <h1>你好，<c:out value="${user.realName}"/></h1>
            <p>今天是 <fmt:formatDate value="${now}" pattern="M 月 d 日 EEEE"/></p>
        </div>
    </header>

    <c:choose>
        <c:when test="${user.role == 'STUDENT'}">
            <div class="grid-2">
                <section class="panel">
                    <div class="panel-header"><h2>今日复习</h2></div>
                    <c:choose>
                        <c:when test="${reviewDue > 0}">
                            <div class="review-due">
                                <p>今天有 <b class="num">${reviewDue}</b> 道错题要复习。答对进入下一阶段，连续答对 3 次就算掌握。</p>
                                <a class="btn btn-primary" href="${pageContext.request.contextPath}/student/review"><ui:icon name="calendar-clock" cls="icon-sm"/>开始复习</a>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="empty">
                                <ui:icon name="calendar-clock"/>
                                <strong>今天没有要复习的题</strong>
                                <p>做完练习后，答错的题会自动进入错题本，并在第 1、2、4、7、15 天提醒你复习。</p>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
                <section class="panel">
                    <div class="panel-header">
                        <h2>进行中的练习</h2>
                        <a class="btn btn-ghost btn-sm" href="${pageContext.request.contextPath}/student/practices">全部练习<ui:icon name="chevron-right" cls="icon-sm"/></a>
                    </div>
                    <c:choose>
                        <c:when test="${empty openPractices}">
                            <div class="empty">
                                <ui:icon name="clipboard-list"/>
                                <strong>现在没有要做的练习</strong>
                                <p>老师发布练习后会出现在这里。截止前答案会自动保存，可以随时回来继续作答。</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap">
                                <table class="table">
                                    <thead><tr><th class="col-title">练习</th><th><span class="sr-only">操作</span></th></tr></thead>
                                    <tbody>
                                    <c:forEach var="p" items="${openPractices}">
                                        <tr>
                                            <td class="col-title">
                                                <span class="stem-cell"><c:out value="${p.title}"/></span>
                                                <div class="cell-sub"><c:out value="${p.courseName}"/> · ${p.questionCount} 题 · ${p.endAtText} 截止</div>
                                            </td>
                                            <td>
                                                <div class="row-actions is-nowrap">
                                                    <c:choose>
                                                        <c:when test="${p.myStatus == 'IN_PROGRESS'}">
                                                            <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/student/practices/answer?id=${p.id}">继续作答</a>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <form method="post" action="${pageContext.request.contextPath}/student/practices/start">
                                                                <input type="hidden" name="id" value="${p.id}">
                                                                <button class="btn btn-primary btn-sm" type="submit">开始作答</button>
                                                            </form>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </td>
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
        <c:when test="${user.role == 'TEACHER'}">
            <div class="grid-2">
                <section class="panel">
                    <div class="panel-header"><h2>待处理</h2></div>
                    <div class="empty">
                        <ui:icon name="inbox"/>
                        <strong>没有待处理的事项</strong>
                        <p>AI 生成后等你审核的题目、需要复核分数的简答题，会集中出现在这里。</p>
                    </div>
                </section>
                <section class="panel">
                    <div class="panel-header">
                        <h2>题库</h2>
                        <c:if test="${not empty courses}">
                            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/teacher/questions/new"><ui:icon name="plus" cls="icon-sm"/>新建题目</a>
                        </c:if>
                    </div>
                    <c:choose>
                        <c:when test="${empty courses}">
                            <div class="empty">
                                <ui:icon name="library-big"/>
                                <strong>你还没有任教的课程</strong>
                                <p>管理员把课程指定给你之后，就可以按知识点录入题目，或者用 Excel 批量导入。</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap">
                                <table class="table">
                                    <thead><tr><th>课程</th><th class="num">知识点</th><th class="num">题目</th></tr></thead>
                                    <tbody>
                                    <c:forEach var="c" items="${courses}">
                                        <tr>
                                            <td><a href="${pageContext.request.contextPath}/teacher/questions?courseId=${c.id}"><c:out value="${c.name}"/></a></td>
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
                    <div class="panel-header"><h2>用户与课程</h2></div>
                    <div class="empty">
                        <ui:icon name="users"/>
                        <strong>用户管理即将开放</strong>
                        <p>开放后可以创建教师和学生账号、重置密码。建课程、指定任课教师和选课学生已经可以在“课程管理”里操作。</p>
                    </div>
                </section>
                <section class="panel">
                    <div class="panel-header"><h2>AI 调用</h2></div>
                    <div class="empty">
                        <ui:icon name="activity"/>
                        <strong>还没有调用记录</strong>
                        <p>每次 AI 出题、判分建议和错因分析都会记录用时、Token 和结果，用来统计用量和每日额度。</p>
                    </div>
                </section>
            </div>
        </c:otherwise>
    </c:choose>
</ui:app>
