<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="running" value="${not empty job && not job.done}"/>
<%-- AI 出题与审核：出题在后台线程池里跑，进行中时页面每 2 秒刷新一次看进度；生成的题都是“待审核”，通过后才能组卷 --%>
<ui:app title="AI 出题审核" active="ai" refresh="${running ? '2' : ''}">
    <header class="page-header">
        <div>
            <h1>AI 出题审核</h1>
            <c:if test="${adoption.total > 0}">
                <p class="num">累计生成 ${adoption.total} 道 · 通过 ${adoption.approved} · 驳回 ${adoption.rejected} · 待审核 ${adoption.pending}<c:if test="${adoption.rate >= 0}"> · 采纳率 ${adoption.rate}%</c:if></p>
            </c:if>
        </div>
    </header>

    <c:if test="${not empty job && job.done}">
        <c:choose>
            <c:when test="${job.failed}">
                <div class="alert alert-error" role="alert">
                    <ui:icon name="circle-alert"/>
                    <span>这次没有生成出可用的题（<c:out value="${job.target}"/>）。<c:if test="${not empty job.error}">原因：<c:out value="${job.error}"/>。</c:if>可以换个知识点或稍后再试。</span>
                </div>
            </c:when>
            <c:otherwise>
                <div class="alert alert-success" role="status">
                    <ui:icon name="circle-check"/>
                    <span>
                        已生成 ${job.saved} 道${job.type.label}题，在下面待审核。
                        <c:if test="${job.discarded > 0}">另有 ${job.discarded} 道格式不合格，重试后仍不合格，已丢弃。</c:if>
                        <c:if test="${job.duplicates > 0}">${job.duplicates} 道和题库里已有的题重复，没有保存。</c:if>
                        <c:if test="${not empty job.spread}">按子知识点自动归类：<c:out value="${job.spread}"/>。审核时可以在“修改”里改知识点。</c:if>
                    </span>
                </div>
            </c:otherwise>
        </c:choose>
    </c:if>

    <section class="panel" aria-labelledby="gen-title">
        <div class="panel-header">
            <h2 id="gen-title">生成题目</h2>
            <p>一次最多 ${maxCount} 道，计入今天的 AI 使用次数</p>
        </div>
        <c:choose>
            <c:when test="${running}">
                <div class="ai-note is-waiting" role="status">
                    <div class="ai-note-head"><ui:icon name="bot"/><span>AI 正在出题…</span></div>
                    <span><c:out value="${job.target}"/> · ${job.count} 道${job.type.label}题。页面会自动刷新，生成完就能在下面审核。</span>
                </div>
            </c:when>
            <c:when test="${empty kps}">
                <p class="hint">你任教的课程里还没有知识点。先到“课程与知识点”里建好知识点，再来让 AI 出题。</p>
            </c:when>
            <c:otherwise>
                <form class="form" method="post" action="${ctx}/teacher/ai/generate"><ui:csrf/>
                    <div class="field-row">
                        <div class="field">
                            <label for="kpId">知识点</label>
                            <select class="select" id="kpId" name="kpId" required>
                                <c:forEach var="c" items="${courses}">
                                    <optgroup label="<c:out value='${c.name}'/>">
                                        <c:forEach var="kp" items="${kps}">
                                            <c:if test="${kp.courseId == c.id}">
                                                <option value="${kp.id}" ${kp.id == form.kpId ? 'selected' : ''}><c:out value="${kp.fullName}"/></option>
                                            </c:if>
                                        </c:forEach>
                                    </optgroup>
                                </c:forEach>
                            </select>
                            <span class="hint">选一级知识点时，AI 会把每道题归到它下面最贴切的二级知识点；没有二级知识点就都挂在一级上。</span>
                        </div>
                        <div class="field">
                            <label for="type">题型</label>
                            <select class="select" id="type" name="type">
                                <c:forEach var="t" items="${types}">
                                    <option value="${t}" ${t == form.type ? 'selected' : ''}>${t.label}</option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="difficulty">难度</label>
                            <select class="select" id="difficulty" name="difficulty">
                                <option value="1" ${form.difficulty == 1 ? 'selected' : ''}>易</option>
                                <option value="2" ${form.difficulty == 2 ? 'selected' : ''}>中</option>
                                <option value="3" ${form.difficulty == 3 ? 'selected' : ''}>难</option>
                            </select>
                        </div>
                        <div class="field">
                            <label for="count">数量</label>
                            <input class="input" id="count" name="count" type="number" min="1" max="${maxCount}" value="${form.count}" required>
                        </div>
                    </div>
                    <div class="form-actions">
                        <button class="btn btn-primary" type="submit"><ui:icon name="bot"/>生成题目</button>
                    </div>
                </form>
            </c:otherwise>
        </c:choose>
    </section>

    <section class="panel" aria-labelledby="pending-title">
        <div class="panel-header">
            <div class="title-row">
                <h2 id="pending-title">待审核</h2>
                <ui:help label="审核规则"><p>通过后进题库、状态为已启用，才能组卷。</p><p>要修改就先在题目表单里改，保存后回来再通过。</p><p>驳回的题不进题库，但会保留，用来统计采纳率。</p></ui:help>
            </div>
        </div>
        <c:choose>
            <c:when test="${empty page.items}">
                <div class="empty">
                    <ui:icon name="inbox"/>
                    <strong>没有待审核的题</strong>
                    <p>用上面的表单让 AI 出一批题，生成的题会出现在这里。</p>
                </div>
            </c:when>
            <c:otherwise>
                <ol class="paper">
                    <c:forEach var="q" items="${page.items}">
                        <c:url var="editUrl" value="/teacher/questions/edit">
                            <c:param name="id" value="${q.id}"/>
                            <c:param name="back" value="/teacher/ai"/>
                        </c:url>
                        <li class="question" id="q-${q.id}">
                            <div class="question-meta">
                                <span><c:out value="${q.courseName}"/> · <c:out value="${q.kpName}"/></span>
                                <span>${q.type.label}</span>
                                <span>${q.difficultyLabel}</span>
                                <span class="chip chip-${q.status.chip}">${q.status.label}</span>
                            </div>
                            <div class="stem rich"><c:out value="${q.stem}"/></div>
                            <c:if test="${q.type.choice}">
                                <ul class="options">
                                    <c:forEach var="o" items="${q.options}">
                                        <li class="option"><span class="option-letter">${o.key}.</span><span class="option-text rich"><c:out value="${o.text}"/></span></li>
                                    </c:forEach>
                                </ul>
                            </c:if>
                            <div class="answer-key">
                                <span class="answer-key-label">${q.type == 'SHORT' ? '参考答案' : '答案'}</span>
                                <span class="answer-key-text rich"><c:out value="${q.answerText}"/></span>
                            </div>
                            <c:if test="${not empty q.analysis}"><div class="hint">解析：<span class="rich"><c:out value="${q.analysis}"/></span></div></c:if>
                            <div class="row-actions">
                                <form method="post" action="${ctx}/teacher/ai/review"><ui:csrf/>
                                    <input type="hidden" name="id" value="${q.id}">
                                    <input type="hidden" name="decision" value="reject">
                                    <button class="btn btn-ghost btn-sm is-danger" type="submit"><ui:icon name="x" cls="icon-sm"/>驳回</button>
                                </form>
                                <a class="btn btn-ghost btn-sm" href="${editUrl}"><ui:icon name="pencil" cls="icon-sm"/>修改</a>
                                <form method="post" action="${ctx}/teacher/ai/review"><ui:csrf/>
                                    <input type="hidden" name="id" value="${q.id}">
                                    <input type="hidden" name="decision" value="approve">
                                    <button class="btn btn-secondary btn-sm" type="submit"><ui:icon name="check" cls="icon-sm"/>通过</button>
                                </form>
                            </div>
                        </li>
                    </c:forEach>
                </ol>
                <ui:pager page="${page}" path="/teacher/ai" unit="道"/>
            </c:otherwise>
        </c:choose>
    </section>
</ui:app>
