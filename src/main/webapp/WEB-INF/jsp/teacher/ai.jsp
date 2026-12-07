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
                    <span>未生成可用题目（<c:out value="${job.target}"/>）。<c:if test="${not empty job.error}">原因：<c:out value="${job.error}"/>。</c:if>请更换知识点或稍后重试。</span>
                </div>
            </c:when>
            <c:otherwise>
                <div class="alert alert-success" role="status">
                    <ui:icon name="circle-check"/>
                    <span>
                        已生成 ${job.saved} 道${job.type.label}题，待审核。
                        <c:if test="${job.discarded > 0}">${job.discarded} 道格式不合格，已丢弃。</c:if>
                        <c:if test="${job.duplicates > 0}">${job.duplicates} 道与题库重复，未保存。</c:if>
                        <c:if test="${not empty job.spread}">已按子知识点归类：<c:out value="${job.spread}"/>。</c:if>
                    </span>
                </div>
            </c:otherwise>
        </c:choose>
    </c:if>

    <section class="panel" aria-labelledby="gen-title">
        <div class="panel-header">
            <h2 id="gen-title">生成题目</h2>
            <p>每次最多 ${maxCount} 道，计入每日额度</p>
        </div>
        <c:choose>
            <c:when test="${running}">
                <div class="ai-note is-waiting" role="status">
                    <div class="ai-note-head"><ui:icon name="bot"/><span>AI 正在出题…</span></div>
                    <span><c:out value="${job.target}"/> · ${job.count} 道${job.type.label}题，完成后自动刷新。</span>
                </div>
            </c:when>
            <c:when test="${empty kps}">
                <p class="hint">任教课程暂无知识点，请先在“课程与知识点”中创建。</p>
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
                            <span class="hint">选择一级知识点时，题目将自动归入最相近的二级知识点。</span>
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
                <ui:help label="审核规则"><p>通过后题目进入题库并启用，可用于组卷。</p><p>如需修改，先在题目表单中编辑保存，再回到此处通过。</p><p>驳回的题目不进入题库，仅保留用于统计采纳率。</p></ui:help>
            </div>
        </div>
        <c:choose>
            <c:when test="${empty page.items}">
                <div class="empty">
                    <ui:icon name="inbox"/>
                    <strong>暂无待审核题目</strong>
                    <p>AI 生成的题目将在此审核。</p>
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
                                <span class="q-type">${q.type.label}</span>
                                <span class="q-path"><c:out value="${q.courseName}"/><span class="sep">/</span><c:out value="${q.kpName}"/></span>
                                <span class="q-facts">
                                    <span>难度 <b>${q.difficultyLabel}</b></span>
                                    <span class="chip chip-${q.status.chip}">${q.status.label}</span>
                                </span>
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
                                <span class="answer-key-label">${q.type == 'SHORT' ? '参考答案' : '正确答案'}</span>
                                <span class="answer-key-text rich"><c:out value="${q.answerText}"/></span>
                            </div>
                            <c:if test="${not empty q.analysis}"><div class="hint">解析：<span class="rich"><c:out value="${q.analysis}"/></span></div></c:if>
                            <div class="row-actions">
                                <form method="post" action="${ctx}/teacher/ai/review" data-confirm="确定驳回此题？驳回后不进入题库。"><ui:csrf/>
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
