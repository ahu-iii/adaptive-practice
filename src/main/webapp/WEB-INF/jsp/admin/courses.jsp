<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="课程管理" active="courses">
    <header class="page-header">
        <div>
            <h1>课程管理</h1>
            <p>建课程、指定任课教师、维护选课名单。知识点和题目由任课教师自己维护。</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-primary" href="${ctx}/admin/courses/edit"><ui:icon name="plus"/>新建课程</a>
        </div>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="book-open"/>
                <strong>还没有课程</strong>
                <p>新建课程并指定任课教师后，教师就能在“课程与知识点”里维护知识点、录入题目。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <div class="table-wrap">
                    <table class="table">
                        <thead>
                        <tr>
                            <th>课程</th>
                            <th>任课教师</th>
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
                                <td><c:out value="${c.teacherName}"/></td>
                                <td class="num">${c.studentCount}</td>
                                <td class="num">${c.kpCount}</td>
                                <td class="num">${c.questionCount}</td>
                                <td>
                                    <div class="row-actions">
                                        <a class="btn btn-ghost btn-sm" href="${ctx}/admin/courses/edit?id=${c.id}"><ui:icon name="pencil" cls="icon-sm"/>编辑</a>
                                        <form method="post" action="${ctx}/admin/courses/delete"
                                              data-confirm="确定删除课程“${fn:escapeXml(c.name)}”吗？">
                                            <input type="hidden" name="id" value="${c.id}">
                                            <button class="btn btn-ghost btn-sm is-danger" type="submit"><ui:icon name="trash-2" cls="icon-sm"/>删除</button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
                <p class="hint">课程下还有知识点、题目或练习时不能删除。</p>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
