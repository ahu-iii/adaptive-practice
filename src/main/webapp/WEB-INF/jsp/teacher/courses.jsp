<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="课程与知识点" active="courses">
    <header class="page-header">
        <div>
            <h1>课程与知识点</h1>
            <p>你任教的课程。题目按知识点归类，随机组卷和掌握度统计都按知识点来算。</p>
        </div>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="book-open"/>
                <strong>你还没有任教的课程</strong>
                <p>课程由管理员创建并指定任课教师。指定给你之后，会出现在这里。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <div class="table-wrap">
                    <table class="table">
                        <thead>
                        <tr>
                            <th>课程</th>
                            <th class="num">选课学生</th>
                            <th class="num">知识点</th>
                            <th class="num">题目</th>
                            <th><span class="sr-only">操作</span></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="c" items="${courses}">
                            <tr>
                                <td>
                                    <strong><c:out value="${c.name}"/></strong>
                                    <c:if test="${not empty c.description}"><div class="cell-sub"><c:out value="${c.description}"/></div></c:if>
                                </td>
                                <td class="num">${c.studentCount}</td>
                                <td class="num">${c.kpCount}</td>
                                <td class="num">${c.questionCount}</td>
                                <td>
                                    <div class="row-actions">
                                        <a class="btn btn-secondary btn-sm" href="${ctx}/teacher/knowledge-points?courseId=${c.id}">管理知识点</a>
                                        <a class="btn btn-ghost btn-sm" href="${ctx}/teacher/questions?courseId=${c.id}">查看题库<ui:icon name="arrow-right" cls="icon-sm"/></a>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
