<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="isNew" value="${empty course.id}"/>
<ui:app title="${isNew ? '新建课程' : '编辑课程'}" active="courses">
    <header class="page-header">
        <div>
            <h1>${isNew ? '新建课程' : '编辑课程'}</h1>
            <p>任课教师可以维护这门课的知识点和题库；选课学生能参加这门课的练习。</p>
        </div>
    </header>

    <section class="panel form-narrow">
        <form class="form" method="post" action="${ctx}/admin/courses/save">
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert"><ui:icon name="circle-alert"/><span><c:out value="${error}"/></span></div>
            </c:if>
            <c:if test="${not isNew}"><input type="hidden" name="id" value="${course.id}"></c:if>

            <div class="field">
                <label for="name">课程名称</label>
                <input class="input" id="name" name="name" maxlength="100" required value="<c:out value='${course.name}'/>">
            </div>
            <div class="field">
                <label for="description">课程简介</label>
                <textarea class="textarea" id="description" name="description" maxlength="500" rows="3"><c:out value="${course.description}"/></textarea>
                <span class="hint">选填，500 字以内。</span>
            </div>
            <div class="field">
                <label for="teacherId">任课教师</label>
                <select class="select" id="teacherId" name="teacherId" required>
                    <option value="">请选择</option>
                    <c:forEach var="t" items="${teachers}">
                        <option value="${t.id}" ${t.id == course.teacherId ? 'selected' : ''}><c:out value="${t.realName}"/>（<c:out value="${t.username}"/>）</option>
                    </c:forEach>
                </select>
            </div>
            <fieldset class="field fieldset">
                <legend class="field-label">选课学生</legend>
                <c:choose>
                    <c:when test="${empty students}">
                        <span class="hint">系统里还没有学生账号。</span>
                    </c:when>
                    <c:otherwise>
                        <div class="check-grid">
                            <c:forEach var="s" items="${students}">
                                <label class="check">
                                    <input type="checkbox" name="studentId" value="${s.id}" ${studentIds.contains(s.id) ? 'checked' : ''}>
                                    <span><c:out value="${s.realName}"/> <span class="muted"><c:out value="${s.username}"/></span></span>
                                </label>
                            </c:forEach>
                        </div>
                    </c:otherwise>
                </c:choose>
            </fieldset>

            <div class="form-actions">
                <button class="btn btn-primary" type="submit">${isNew ? '创建课程' : '保存课程'}</button>
                <a class="btn btn-ghost" href="${ctx}/admin/courses">取消</a>
            </div>
        </form>
    </section>
</ui:app>
