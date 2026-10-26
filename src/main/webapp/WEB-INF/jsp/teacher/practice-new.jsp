<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="新建练习" active="practices">
    <header class="page-header">
        <div>
            <h1>新建练习</h1>
            <p>先保存为草稿，下一步往试卷里加题。发布之前学生看不到。</p>
        </div>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="clipboard-list"/>
                <strong>你还没有任教的课程</strong>
                <p>管理员把课程指定给你之后才能新建练习。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel form-narrow">
                <form class="form" method="post" action="${ctx}/teacher/practices/create" novalidate>
                    <c:if test="${not empty error}">
                        <div class="alert alert-error" role="alert"><ui:icon name="circle-alert"/><span><c:out value="${error}"/></span></div>
                    </c:if>
                    <div class="field">
                        <label for="courseId">课程</label>
                        <select class="select" id="courseId" name="courseId">
                            <c:forEach var="c" items="${courses}">
                                <option value="${c.id}" ${c.id == p.courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                            </c:forEach>
                        </select>
                        <span class="hint">只能从这门课的题库里组卷，发布给这门课的选课学生。建好后不能换课程。</span>
                    </div>
                    <div class="field">
                        <label for="title">标题</label>
                        <input class="input" id="title" name="title" maxlength="200" required value="<c:out value='${p.title}'/>"
                               placeholder="例如：第二章 Servlet 生命周期小测">
                    </div>
                    <div class="field-row">
                        <div class="field">
                            <label for="startAt">开始时间</label>
                            <input class="input" type="datetime-local" id="startAt" name="startAt" value="${p.startAtInput}" required>
                        </div>
                        <div class="field">
                            <label for="endAt">截止时间</label>
                            <input class="input" type="datetime-local" id="endAt" name="endAt" value="${p.endAtInput}" required>
                        </div>
                    </div>
                    <span class="hint">开始时间早于发布时间也可以，表示发布后立即开放。草稿阶段随时可以改。</span>
                    <div class="form-actions">
                        <button class="btn btn-primary" type="submit">保存草稿，去组卷</button>
                        <a class="btn btn-ghost" href="${ctx}/teacher/practices">取消</a>
                    </div>
                </form>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
