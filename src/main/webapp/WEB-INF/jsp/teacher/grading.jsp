<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="简答题复核" active="grading">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1>简答题复核</h1>
                <ui:help label="复核规则"><p>客观题交卷时已自动判分，这里只给作答了的简答题打分。<c:if test="${applicationScope.aiEnabled}">AI 的建议分可以采纳，也可以改。</c:if></p><p>一份答卷的简答题全部复核完就出分；没拿满分的简答题进学生的错题本。</p></ui:help>
            </div>
        </div>
    </header>

    <c:choose>
        <c:when test="${empty rows}">
            <div class="empty">
                <ui:icon name="file-check"/>
                <strong>没有待复核的答卷</strong>
                <p>含简答题的练习有学生交卷后，会出现在这里。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <div class="table-wrap">
                    <table class="table">
                        <thead>
                        <tr>
                            <th class="col-title">练习</th>
                            <th class="col-center">练习状态</th>
                            <th class="col-center">截止时间</th>
                            <th class="col-center">待复核答卷</th>
                            <th class="col-center">待复核简答题</th>
                            <c:if test="${applicationScope.aiEnabled}"><th class="col-center">AI 建议</th></c:if>
                            <th><span class="sr-only">操作</span></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="r" items="${rows}">
                            <c:url var="url" value="/teacher/grading/practice"><c:param name="id" value="${r.practiceId}"/></c:url>
                            <tr>
                                <td class="col-title">
                                    <a class="stem-cell" href="${url}"><c:out value="${r.title}"/></a>
                                    <div class="cell-sub"><c:out value="${r.courseName}"/></div>
                                </td>
                                <td class="col-center"><span class="chip chip-${r.status.chip}">${r.status.label}</span></td>
                                <td class="col-center cell-nowrap">${r.endAtText}</td>
                                <td class="col-center num">${r.submissions}</td>
                                <td class="col-center num">${r.answers}</td>
                                <c:if test="${applicationScope.aiEnabled}">
                                    <td class="col-center cell-nowrap">
                                        已给出 ${r.aiDone}
                                        <c:if test="${r.aiPending > 0}"><div class="cell-sub">生成中 ${r.aiPending}</div></c:if>
                                        <c:if test="${r.aiFailed > 0}"><div class="cell-sub">失败 ${r.aiFailed}</div></c:if>
                                    </td>
                                </c:if>
                                <td>
                                    <div class="row-actions">
                                        <a class="btn btn-ghost btn-sm" href="${url}"><ui:icon name="arrow-right" cls="icon-sm"/>去复核</a>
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
