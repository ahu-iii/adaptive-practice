<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="从题库挑选" active="practices" script="practice">
    <header class="page-header">
        <div>
            <h1>从题库挑选</h1>
            <p>给“<c:out value="${p.title}"/>”加题。只列出 <c:out value="${p.courseName}"/> 里已启用的题，试卷现在有 ${fn:length(inPaper)} 道。</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-secondary" href="${ctx}/teacher/practices/edit?id=${p.id}#paper"><ui:icon name="chevron-left"/>回到试卷</a>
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
                    <input class="input" id="f-keyword" name="keyword" maxlength="100" value="<c:out value='${query.keyword}'/>">
                </div>
            </div>
            <button class="btn btn-secondary" type="submit">筛选</button>
        </form>

        <c:choose>
            <c:when test="${page.total == 0}">
                <div class="empty">
                    <ui:icon name="search"/>
                    <strong>没有符合条件的已启用题目</strong>
                    <p>换个条件看看；停用和待审核的题不能组卷，可以先去题库启用。</p>
                </div>
            </c:when>
            <c:otherwise>
                <form method="post" action="${ctx}/teacher/practices/add" data-pick-form>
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
                                <th>题目</th>
                                <th>题型</th>
                                <th>难度</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="q" items="${page.items}">
                                <c:set var="added" value="${inPaper.contains(q.id)}"/>
                                <tr class="${added ? 'is-added' : ''}">
                                    <td class="col-check">
                                        <input type="checkbox" name="qid" value="${q.id}" id="qid-${q.id}" ${added ? 'disabled checked' : ''}>
                                    </td>
                                    <td>
                                        <label class="stem-cell rich-inline" for="qid-${q.id}"><c:out value="${q.stem}"/></label>
                                        <div class="cell-sub">
                                            <c:out value="${q.kpName}"/>
                                            <c:if test="${added}"> · 已在试卷里</c:if>
                                        </div>
                                    </td>
                                    <td class="cell-nowrap">${q.type.label}</td>
                                    <td class="cell-nowrap">${q.difficultyLabel}</td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                    <div class="form-actions">
                        <button class="btn btn-primary" type="submit" data-pick-submit><ui:icon name="plus"/>加入试卷</button>
                        <span class="hint" data-pick-count>勾选本页的题，加入后排在试卷最后。翻页前先把本页选好的加进去。</span>
                    </div>
                </form>
                <ui:pager page="${page}" path="/teacher/practices/pick" unit="道"/>
            </c:otherwise>
        </c:choose>
    </section>
</ui:app>
