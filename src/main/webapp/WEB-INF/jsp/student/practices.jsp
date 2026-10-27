<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="练习" active="practices">
    <header class="page-header">
        <div>
            <h1>练习</h1>
            <p>截止前答案会自动保存，可以随时回来继续作答；到截止时间还没交卷的，系统会自动交卷。</p>
        </div>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="clipboard-list"/>
                <strong>你还没有选课</strong>
                <p>练习发布在课程里。管理员把你加入课程后，老师发布的练习会出现在这里。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <form class="filter-bar" method="get" action="${ctx}/student/practices" role="search">
                    <div class="field">
                        <label for="f-course">课程</label>
                        <select class="select" id="f-course" name="courseId" data-autosubmit>
                            <option value="">全部课程</option>
                            <c:forEach var="c" items="${courses}">
                                <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                    <noscript><button class="btn btn-secondary" type="submit">筛选</button></noscript>
                </form>
            </section>

            <c:choose>
                <c:when test="${empty practices}">
                    <div class="empty">
                        <ui:icon name="clipboard-list"/>
                        <strong>${empty courseId ? '暂时没有练习' : '这门课暂时没有练习'}</strong>
                        <p>老师发布练习后会出现在这里，开放作答前也能看到开始时间。</p>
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
                                    <th class="col-center">我的作答</th>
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
                                        <td class="col-center">
                                            <span class="chip chip-${p.status.chip}">${p.status.label}</span>
                                            <c:if test="${not empty p.phaseHint}"><div class="cell-sub cell-nowrap">${p.phaseHint}</div></c:if>
                                        </td>
                                        <td class="col-center">
                                            <c:choose>
                                                <c:when test="${not empty p.myStatus}">
                                                    <span class="chip chip-${p.myStatus.chip}">${p.myStatus.label}</span>
                                                    <c:if test="${not empty p.myScoreHint}"><div class="cell-sub cell-nowrap num">${p.myScoreHint}</div></c:if>
                                                </c:when>
                                                <c:otherwise><span class="muted">未开始</span></c:otherwise>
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
                                                        <form method="post" action="${ctx}/student/practices/start">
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
