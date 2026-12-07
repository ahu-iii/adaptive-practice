<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="练习管理" active="practices">
    <header class="page-header">
        <div>
            <h1>练习管理</h1>
        </div>
        <c:if test="${not empty courses}">
            <div class="page-actions">
                <a class="btn btn-primary" href="${ctx}/teacher/practices/new${empty courseId ? '' : '?courseId='.concat(courseId)}"><ui:icon name="plus"/>新建练习</a>
            </div>
        </c:if>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="clipboard-list"/>
                <strong>尚未分配任教课程</strong>
                <p>管理员指定任课后方可组卷发布。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <form class="filter-bar panel-toolbar" method="get" action="${ctx}/teacher/practices" role="search">
                    <div class="field">
                        <label for="f-course">课程</label>
                        <select class="select" id="f-course" name="courseId" data-autosubmit>
                            <option value="">全部课程</option>
                            <c:forEach var="c" items="${courses}">
                                <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="field">
                        <label for="f-status">状态</label>
                        <select class="select" id="f-status" name="status" data-autosubmit>
                            <option value="">全部状态</option>
                            <c:forEach var="s" items="${statuses}">
                                <option value="${s}" ${s == status ? 'selected' : ''}>${s.label}</option>
                            </c:forEach>
                        </select>
                    </div>
                    <noscript><button class="btn btn-secondary" type="submit">筛选</button></noscript>
                    <c:if test="${not empty courseId || not empty status}">
                        <a class="btn btn-ghost" href="${ctx}/teacher/practices">清空条件</a>
                    </c:if>
                </form>

                <c:choose>
                    <c:when test="${empty practices && (not empty courseId || not empty status)}">
                        <div class="empty">
                            <ui:icon name="search"/>
                            <strong>没有符合条件的练习</strong>
                            <p>请调整筛选条件。</p>
                        </div>
                    </c:when>
                    <c:when test="${empty practices}">
                        <div class="empty">
                            <ui:icon name="clipboard-list"/>
                            <strong>暂无练习</strong>
                            <p>新建草稿并组卷后即可发布。</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-title">练习</th>
                                    <th class="col-center">题数</th>
                                    <th class="col-center">总分</th>
                                    <th class="col-center">作答时间</th>
                                    <th class="col-center">状态</th>
                                    <th class="col-center">已开始作答</th>
                                    <th><span class="sr-only">操作</span></th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="p" items="${practices}">
                                    <c:url var="editUrl" value="/teacher/practices/edit"><c:param name="id" value="${p.id}"/></c:url>
                                    <tr id="p-${p.id}">
                                        <td class="col-title">
                                            <a class="stem-cell" href="${editUrl}"><c:out value="${p.title}"/></a>
                                            <div class="cell-sub"><c:out value="${p.courseName}"/></div>
                                        </td>
                                        <td class="col-center">${p.questionCount}</td>
                                        <td class="col-center">${p.totalScoreText}</td>
                                        <td class="col-center cell-nowrap">${p.startAtText}<br><span class="muted">至 ${p.endAtText}</span></td>
                                        <td class="col-center">
                                            <span class="chip chip-${p.status.chip}">${p.status.label}</span>
                                            <c:if test="${not empty p.phaseHint}"><div class="cell-sub cell-nowrap">${p.phaseHint}</div></c:if>
                                        </td>
                                        <td class="col-center">${p.status == 'DRAFT' ? '—' : p.startedCount}</td>
                                        <td>
                                            <div class="row-actions">
                                                <%-- 草稿可以改试卷；发布后试卷以快照为准，只能查看或撤回 --%>
                                                <c:choose>
                                                    <c:when test="${p.status == 'DRAFT'}">
                                                        <a class="btn btn-ghost btn-sm" href="${editUrl}"><ui:icon name="pencil" cls="icon-sm"/>编辑</a>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <a class="btn btn-ghost btn-sm" href="${editUrl}"><ui:icon name="arrow-right" cls="icon-sm"/>查看</a>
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
        </c:otherwise>
    </c:choose>
</ui:app>
