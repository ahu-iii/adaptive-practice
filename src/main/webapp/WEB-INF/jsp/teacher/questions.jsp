<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="题库" active="questions">
    <header class="page-header">
        <div>
            <h1>题库</h1>
            <p>只有“已启用”的题会被组进练习。被练习用过的题不能删除，可以停用。</p>
        </div>
        <c:if test="${not empty courses}">
            <div class="page-actions">
                <a class="btn btn-secondary" href="${ctx}/teacher/questions/import${empty query.courseId ? '' : '?courseId='.concat(query.courseId)}"><ui:icon name="upload"/>Excel 导入</a>
                <a class="btn btn-primary" href="${ctx}/teacher/questions/new${empty query.courseId ? '' : '?courseId='.concat(query.courseId)}"><ui:icon name="plus"/>新建题目</a>
            </div>
        </c:if>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="library-big"/>
                <strong>你还没有任教的课程</strong>
                <p>题目要归到某门课的知识点下。管理员把课程指定给你之后，就可以在这里录入题目。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel">
                <form class="filter-bar panel-toolbar" method="get" action="${ctx}/teacher/questions" role="search">
                    <div class="field">
                        <label for="f-course">课程</label>
                        <select class="select" id="f-course" name="courseId" data-autosubmit data-clear="kpId">
                            <option value="">全部课程</option>
                            <c:forEach var="c" items="${courses}">
                                <option value="${c.id}" ${c.id == query.courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="field">
                        <label for="f-kp">知识点</label>
                        <select class="select" id="f-kp" name="kpId" ${empty query.courseId ? 'disabled title="先选课程"' : ''}>
                            <option value="">${empty query.courseId ? '先选课程' : '全部知识点'}</option>
                            <c:forEach var="kp" items="${kps}">
                                <option value="${kp.id}" ${kp.id == query.kpId ? 'selected' : ''}>${kp.topLevel ? '' : '　'}<c:out value="${kp.name}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="field">
                        <label for="f-type">题型</label>
                        <select class="select" id="f-type" name="type">
                            <option value="">全部题型</option>
                            <c:forEach var="t" items="${types}">
                                <option value="${t}" ${t == query.type ? 'selected' : ''}>${t.label}</option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="field">
                        <label for="f-diff">难度</label>
                        <select class="select" id="f-diff" name="difficulty">
                            <option value="">全部难度</option>
                            <option value="1" ${query.difficulty == 1 ? 'selected' : ''}>易</option>
                            <option value="2" ${query.difficulty == 2 ? 'selected' : ''}>中</option>
                            <option value="3" ${query.difficulty == 3 ? 'selected' : ''}>难</option>
                        </select>
                    </div>
                    <div class="field">
                        <label for="f-status">状态</label>
                        <select class="select" id="f-status" name="status">
                            <option value="">全部状态</option>
                            <c:forEach var="s" items="${statuses}">
                                <option value="${s}" ${s == query.status ? 'selected' : ''}>${s.label}</option>
                            </c:forEach>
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
                    <c:if test="${query.filtered}">
                        <a class="btn btn-ghost" href="${ctx}/teacher/questions${empty query.courseId ? '' : '?courseId='.concat(query.courseId)}">清空条件</a>
                    </c:if>
                </form>

                <c:choose>
                    <c:when test="${page.total == 0 && query.filtered}">
                        <div class="empty">
                            <ui:icon name="search"/>
                            <strong>没有符合条件的题目</strong>
                            <p>换个关键词，或者清空筛选条件再看看。</p>
                        </div>
                    </c:when>
                    <c:when test="${page.total == 0}">
                        <div class="empty">
                            <ui:icon name="library-big"/>
                            <strong>${empty query.courseId ? '题库还是空的' : '这门课还没有题目'}</strong>
                            <p>可以逐题录入，也可以下载 Excel 模板批量填写后导入。录入前先在“课程与知识点”里建好知识点。</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-title">题目</th>
                                    <th class="col-center">题型</th>
                                    <th class="col-center">难度</th>
                                    <th class="col-center">状态</th>
                                    <th><span class="sr-only">操作</span></th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="q" items="${page.items}">
                                    <c:url var="editUrl" value="/teacher/questions/edit">
                                        <c:param name="id" value="${q.id}"/>
                                        <c:param name="back" value="${back}"/>
                                    </c:url>
                                    <tr id="q-${q.id}">
                                        <td class="col-title">
                                            <a class="stem-cell rich-inline" href="${editUrl}"><c:out value="${q.stem}"/></a>
                                            <div class="cell-sub">
                                                <c:if test="${empty query.courseId}"><c:out value="${q.courseName}"/> · </c:if><c:out value="${q.kpName}"/>
                                            </div>
                                        </td>
                                        <td class="col-center cell-nowrap">${q.type.label}</td>
                                        <td class="col-center cell-nowrap">${q.difficultyLabel}</td>
                                        <td class="col-center"><span class="chip chip-${q.status.chip}">${q.status.label}</span></td>
                                        <td>
                                            <div class="row-actions is-nowrap">
                                                <a class="btn btn-ghost btn-sm" href="${editUrl}"><ui:icon name="pencil" cls="icon-sm"/>编辑</a>
                                                <c:if test="${q.status == 'ENABLED' || q.status == 'DISABLED'}">
                                                    <form method="post" action="${ctx}/teacher/questions/status">
                                                        <input type="hidden" name="id" value="${q.id}">
                                                        <input type="hidden" name="back" value="<c:out value='${back}'/>">
                                                        <input type="hidden" name="status" value="${q.status == 'ENABLED' ? 'DISABLED' : 'ENABLED'}">
                                                        <button class="btn btn-ghost btn-sm" type="submit">${q.status == 'ENABLED' ? '停用' : '启用'}</button>
                                                    </form>
                                                </c:if>
                                                <form method="post" action="${ctx}/teacher/questions/delete" data-confirm="确定删除这道题吗？删除后不能恢复。">
                                                    <input type="hidden" name="id" value="${q.id}">
                                                    <input type="hidden" name="back" value="<c:out value='${back}'/>">
                                                    <button class="btn btn-ghost btn-sm is-danger" type="submit"><ui:icon name="trash-2" cls="icon-sm"/>删除</button>
                                                </form>
                                            </div>
                                        </td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                        <ui:pager page="${page}" path="/teacher/questions" unit="道"/>
                    </c:otherwise>
                </c:choose>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
