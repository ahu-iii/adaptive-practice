<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="从题库挑选" active="practices" script="practice">
    <header class="page-header">
        <div>
            <h1>从题库挑选</h1>
            <p><c:out value="${p.title}"/> · 试卷现有 ${fn:length(inPaper)} 道</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-secondary" href="${ctx}/teacher/practices/edit?id=${p.id}#paper"><ui:icon name="chevron-left"/>返回试卷</a>
        </div>
    </header>

    <section class="panel">
        <form class="filter-bar panel-toolbar" method="get" action="${ctx}/teacher/practices/pick" role="search">
            <input type="hidden" name="id" value="${p.id}">
            <div class="field">
                <label for="f-kp">知识点</label>
                <select class="select" id="f-kp" name="kpId" data-autosubmit>
                    <option value="">全部知识点</option>
                    <c:forEach var="kp" items="${kps}">
                        <option value="${kp.id}" ${kp.id == query.kpId ? 'selected' : ''}>${kp.topLevel ? '' : '　'}<c:out value="${kp.name}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="field">
                <label for="f-type">题型</label>
                <select class="select" id="f-type" name="type" data-autosubmit>
                    <option value="">全部题型</option>
                    <c:forEach var="t" items="${types}">
                        <option value="${t}" ${t == query.type ? 'selected' : ''}>${t.label}</option>
                    </c:forEach>
                </select>
            </div>
            <div class="field">
                <label for="f-diff">难度</label>
                <select class="select" id="f-diff" name="difficulty" data-autosubmit>
                    <option value="">全部难度</option>
                    <option value="1" ${query.difficulty == 1 ? 'selected' : ''}>易</option>
                    <option value="2" ${query.difficulty == 2 ? 'selected' : ''}>中</option>
                    <option value="3" ${query.difficulty == 3 ? 'selected' : ''}>难</option>
                </select>
            </div>
            <div class="field field-grow">
                <label for="f-keyword">题干关键词</label>
                <div class="input-group">
                    <ui:icon name="search"/>
                    <input class="input" id="f-keyword" name="keyword" maxlength="100" value="<c:out value='${query.keyword}'/>" placeholder="输入关键词回车搜索">
                </div>
            </div>
            <button class="btn btn-secondary" type="submit">搜索</button>
            <c:if test="${not empty query.kpId || not empty query.type || not empty query.difficulty || not empty query.keyword}">
                <a class="btn btn-ghost" href="${ctx}/teacher/practices/pick?id=${p.id}">清空条件</a>
            </c:if>
        </form>

        <c:choose>
            <c:when test="${page.total == 0}">
                <div class="empty">
                    <ui:icon name="search"/>
                    <strong>没有符合条件的题目</strong>
                    <p>此处仅列出已启用的题目。</p>
                </div>
            </c:when>
            <c:otherwise>
                <form method="post" action="${ctx}/teacher/practices/add" data-pick-form><ui:csrf/>
                    <input type="hidden" name="id" value="${p.id}">
                    <input type="hidden" name="back" value="<c:out value='${back}'/>">
                    <div class="table-wrap">
                        <table class="table">
                            <thead>
                            <tr>
                                <th class="col-check">
                                    <label class="sr-only" for="pick-all">全选本页</label>
                                    <input type="checkbox" id="pick-all" data-pick-all>
                                </th>
                                <th class="col-title">题目</th>
                                <th class="col-center">题型</th>
                                <th class="col-center">难度</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="q" items="${page.items}">
                                <c:set var="added" value="${inPaper.contains(q.id)}"/>
                                <tr class="${added ? 'is-added' : ''}">
                                    <td class="col-check">
                                        <input type="checkbox" name="qid" value="${q.id}" id="qid-${q.id}" ${added ? 'disabled checked' : ''}>
                                    </td>
                                    <td class="col-title">
                                        <label class="stem-cell rich-inline" for="qid-${q.id}"><c:out value="${q.stem}"/></label>
                                        <div class="cell-sub">
                                            <c:out value="${q.kpName}"/>
                                            <c:if test="${added}"> · 已在试卷中</c:if>
                                        </div>
                                    </td>
                                    <td class="col-center cell-nowrap">${q.type.label}</td>
                                    <td class="col-center cell-nowrap">${q.difficultyLabel}</td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                    <div class="form-actions">
                        <button class="btn btn-primary" type="submit" data-pick-submit><ui:icon name="plus"/>加入试卷</button>
                        <span class="hint" data-pick-count>加入的题目排在试卷末尾；翻页前请先加入本页所选题目。</span>
                    </div>
                </form>
                <ui:pager page="${page}" path="/teacher/practices/pick" unit="道"/>
            </c:otherwise>
        </c:choose>
    </section>
</ui:app>
