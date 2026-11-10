<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="知识点 · ${course.name}" active="courses">
    <header class="page-header">
        <div>
            <h1><c:out value="${course.name}"/> · 知识点</h1>
            <p>最多两级，题目可以挂在任意一级上。</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/teacher/courses"><ui:icon name="chevron-left"/>全部课程</a>
            <a class="btn btn-secondary" href="${ctx}/teacher/questions?courseId=${course.id}"><ui:icon name="library-big"/>本课题库</a>
        </div>
    </header>

    <section class="panel">
        <div class="panel-header">
            <h2>添加一级知识点</h2>
        </div>
        <form class="filter-bar" method="post" action="${ctx}/teacher/knowledge-points/add"><ui:csrf/>
            <input type="hidden" name="courseId" value="${course.id}">
            <div class="field field-grow">
                <label for="new-top">名称</label>
                <input class="input" id="new-top" name="name" maxlength="100" required placeholder="例如：JDBC">
            </div>
            <button class="btn btn-primary" type="submit"><ui:icon name="plus"/>添加</button>
        </form>
    </section>

    <c:choose>
        <c:when test="${empty tree}">
            <div class="empty">
                <ui:icon name="book-open"/>
                <strong>这门课还没有知识点</strong>
                <p>先按章节添加一级知识点，再在下面添加二级知识点。录入或导入题目时要选知识点。</p>
            </div>
        </c:when>
        <c:otherwise>
            <ul class="kp-tree">
                <c:forEach var="top" items="${tree}" varStatus="ts">
                    <li class="kp-group" id="kp-${top.id}">
                        <div class="kp-row">
                            <span class="kp-name"><c:out value="${top.name}"/></span>
                            <span class="kp-count">${top.questionCount} 道题 · ${fn:length(top.children)} 个子知识点</span>
                            <div class="row-actions">
                                <ui:kpActions kp="${top}" first="${ts.first}" last="${ts.last}"/>
                                <details class="pop">
                                    <summary class="btn btn-ghost btn-sm"><ui:icon name="plus" cls="icon-sm"/>子知识点</summary>
                                    <div class="pop-body">
                                        <form class="form" method="post" action="${ctx}/teacher/knowledge-points/add"><ui:csrf/>
                                            <input type="hidden" name="courseId" value="${course.id}">
                                            <input type="hidden" name="parentId" value="${top.id}">
                                            <div class="field">
                                                <label for="child-${top.id}">在“<c:out value="${top.name}"/>”下添加</label>
                                                <input class="input" id="child-${top.id}" name="name" maxlength="100" required>
                                            </div>
                                            <div class="form-actions">
                                                <button class="btn btn-primary btn-sm" type="submit">添加子知识点</button>
                                                <button class="btn btn-ghost btn-sm" type="button" data-pop-close>取消</button>
                                            </div>
                                        </form>
                                    </div>
                                </details>
                            </div>
                        </div>
                        <c:if test="${not empty top.children}">
                            <ul class="kp-children">
                                <c:forEach var="child" items="${top.children}" varStatus="cs">
                                    <li class="kp-row" id="kp-${child.id}">
                                        <span class="kp-name"><c:out value="${child.name}"/></span>
                                        <span class="kp-count">${child.questionCount} 道题</span>
                                        <div class="row-actions">
                                            <ui:kpActions kp="${child}" first="${cs.first}" last="${cs.last}"/>
                                        </div>
                                    </li>
                                </c:forEach>
                            </ul>
                        </c:if>
                    </li>
                </c:forEach>
            </ul>
            <p class="hint">有子知识点或题目的知识点不能删除。名称里不能有斜杠，因为 Excel 导入用“一级/二级”来指定知识点。</p>
        </c:otherwise>
    </c:choose>
</ui:app>
