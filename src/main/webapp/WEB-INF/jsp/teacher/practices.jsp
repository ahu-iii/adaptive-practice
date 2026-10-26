<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="练习管理" active="practices">
    <header class="page-header">
        <div>
            <h1>练习管理</h1>
            <p>先建草稿、组好试卷，再发布给选课学生。已经有学生开始作答的练习不能撤回。</p>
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
                <strong>你还没有任教的课程</strong>
                <p>练习要发布到某门课。管理员把课程指定给你之后，就可以在这里组卷发布。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <form class="filter-bar" method="get" action="${ctx}/teacher/practices" role="search">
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
                </form>
            </section>

            <c:choose>
                <c:when test="${empty practices && (not empty courseId || not empty status)}">
                    <div class="empty">
                        <ui:icon name="search"/>
                        <strong>没有符合条件的练习</strong>
                        <p>换个课程或状态看看。</p>
                    </div>
                </c:when>
                <c:when test="${empty practices}">
                    <div class="empty">
                        <ui:icon name="clipboard-list"/>
                        <strong>还没有练习</strong>
                        <p>新建一个草稿，从题库挑题或按知识点随机抽题组成试卷，设好截止时间后发布。</p>
                    </div>
                </c:when>
                <c:otherwise>
                    <section class="panel">
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th>练习</th>
                                    <th class="num">题数</th>
                                    <th class="num">总分</th>
                                    <th>作答时间</th>
                                    <th>状态</th>
                                    <th class="num">已开始作答</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="p" items="${practices}">
                                    <tr id="p-${p.id}">
                                        <td>
                                            <a class="stem-cell" href="${ctx}/teacher/practices/edit?id=${p.id}"><c:out value="${p.title}"/></a>
                                            <div class="cell-sub"><c:out value="${p.courseName}"/></div>
                                        </td>
                                        <td class="num">${p.questionCount}</td>
                                        <td class="num">${p.totalScoreText}</td>
                                        <td class="num">${p.startAtText}<br><span class="muted">至 ${p.endAtText}</span></td>
                                        <td><span class="chip chip-${p.status.chip}">${p.phaseLabel}</span></td>
                                        <td class="num">${p.status == 'DRAFT' ? '—' : p.startedCount}</td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </section>
                </c:otherwise>
            </c:choose>
        </c:otherwise>
    </c:choose>
</ui:app>
