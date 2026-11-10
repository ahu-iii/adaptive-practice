<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="练习" active="practices">
    <header class="page-header">
        <div>
            <h1>练习</h1>
        </div>
        <c:if test="${not empty courses}">
            <div class="page-actions">
                <form class="page-filter" method="get" action="${ctx}/student/practices">
                    <label for="f-course">课程</label>
                    <select class="select" id="f-course" name="courseId" data-autosubmit>
                        <option value="">全部课程</option>
                        <c:forEach var="c" items="${courses}">
                            <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                        </c:forEach>
                    </select>
                    <noscript><button class="btn btn-secondary" type="submit">查看</button></noscript>
                </form>
            </div>
        </c:if>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="clipboard-list"/>
                <strong>尚未加入任何课程</strong>
                <p>加入课程后，教师发布的练习将在此列出。</p>
            </div>
        </c:when>
        <c:otherwise>
            <c:choose>
                <c:when test="${empty practices}">
                    <div class="empty">
                        <ui:icon name="clipboard-list"/>
                        <strong>暂无练习</strong>
                        <p>教师发布练习后将在此列出。</p>
                    </div>
                </c:when>
                <c:otherwise>
                    <section class="panel">
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-title">练习</th>
                                    <th class="col-center">作答时间</th>
                                    <th class="col-center">状态</th>
                                    <th class="col-center">我的成绩</th>
                                    <th><span class="sr-only">操作</span></th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="p" items="${practices}">
                                    <c:url var="answerUrl" value="/student/practices/answer"><c:param name="id" value="${p.id}"/></c:url>
                                    <tr id="p-${p.id}">
                                        <td class="col-title">
                                            <span class="stem-cell"><c:out value="${p.title}"/></span>
                                            <div class="cell-sub"><c:out value="${p.courseName}"/> · ${p.questionCount} 题 · ${p.totalScoreText} 分</div>
                                        </td>
                                        <td class="col-center cell-nowrap num">${p.startAtShortText}<br><span class="muted">至 ${p.endAtShortText}</span></td>
                                        <td class="col-center"><span class="chip chip-${p.studentPhaseChip}">${p.studentPhase}</span></td>
                                        <td class="col-center cell-nowrap">
                                            <c:choose>
                                                <%-- 已出分直接写分数；待复核时的客观题分不是最终成绩，不显示 --%>
                                                <c:when test="${not empty p.myScoreText}"><span class="score-cell num"><b>${p.myScoreText}</b> / ${p.totalScoreText}</span></c:when>
                                                <c:when test="${not empty p.myStatus}"><span class="chip chip-${p.myStatus.chip}">${p.myStatus.label}</span></c:when>
                                                <c:when test="${p.studentPhase == '已截止' || p.studentPhase == '已出分'}"><span class="muted">未作答</span></c:when>
                                                <c:otherwise><span class="muted">—</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td>
                                            <div class="row-actions is-nowrap">
                                                <c:choose>
                                                    <c:when test="${p.myStatus == 'IN_PROGRESS' && p.open}">
                                                        <a class="btn btn-primary btn-sm" href="${answerUrl}"><ui:icon name="pencil" cls="icon-sm"/>继续作答</a>
                                                    </c:when>
                                                    <c:when test="${p.myStatus == 'IN_PROGRESS'}">
                                                        <a class="btn btn-ghost btn-sm" href="${answerUrl}"><ui:icon name="arrow-right" cls="icon-sm"/>查看答卷</a>
                                                    </c:when>
                                                    <c:when test="${p.mySubmitted}">
                                                        <c:url var="resultUrl" value="/student/practices/result"><c:param name="id" value="${p.id}"/></c:url>
                                                        <a class="btn btn-secondary btn-sm" href="${resultUrl}"><ui:icon name="arrow-right" cls="icon-sm"/>查看成绩</a>
                                                    </c:when>
                                                    <c:when test="${empty p.myStatus && p.open}">
                                                        <form method="post" action="${ctx}/student/practices/start"><ui:csrf/>
                                                            <input type="hidden" name="id" value="${p.id}">
                                                            <button class="btn btn-primary btn-sm" type="submit"><ui:icon name="pencil" cls="icon-sm"/>开始作答</button>
                                                        </form>
                                                    </c:when>
                                                </c:choose>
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
        </c:otherwise>
    </c:choose>
</ui:app>
