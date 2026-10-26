<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="我的课程" active="courses">
    <header class="page-header">
        <div>
            <h1>我的课程</h1>
            <p>你选的课程。老师在课程里发布的练习会出现在“练习”页。</p>
        </div>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="book-open"/>
                <strong>你还没有选课</strong>
                <p>管理员把你加入课程后，这里会列出课程和任课教师，老师发布的练习也会随之出现。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <div class="table-wrap">
                    <table class="table">
                        <thead>
                        <tr>
                            <th class="col-title">课程</th>
                            <th class="col-center">任课教师</th>
                            <th class="col-center">练习</th>
                            <th class="col-center">可以作答</th>
                            <th><span class="sr-only">操作</span></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="c" items="${courses}">
                            <c:url var="practicesUrl" value="/student/practices"><c:param name="courseId" value="${c.id}"/></c:url>
                            <tr>
                                <td class="col-title">
                                    <a class="stem-cell" href="${practicesUrl}"><c:out value="${c.name}"/></a>
                                    <c:if test="${not empty c.description}"><div class="cell-sub"><c:out value="${c.description}"/></div></c:if>
                                </td>
                                <td class="col-center cell-nowrap"><c:out value="${c.teacherName}"/></td>
                                <td class="col-center">${c.practiceCount}</td>
                                <td class="col-center">${c.openPracticeCount}</td>
                                <td>
                                    <div class="row-actions">
                                        <a class="btn btn-ghost btn-sm" href="${practicesUrl}"><ui:icon name="arrow-right" cls="icon-sm"/>看练习</a>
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
