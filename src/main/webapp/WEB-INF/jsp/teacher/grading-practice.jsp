<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="p" value="${view.practice}"/>
<c:set var="ai" value="${applicationScope.aiEnabled}"/>
<%-- 一次练习的简答题复核：按试卷顺序每道简答题一块，下面逐份答案。AI 建议只是参考，教师提交的分数才算成绩；AI 关掉时不显示任何 AI 内容 --%>
<ui:app title="复核：${p.title}" active="grading">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1><c:out value="${p.title}"/></h1>
                <span class="chip chip-${p.status.chip}">${p.status.label}</span>
            </div>
            <p>
                <c:out value="${p.courseName}"/> · 截止 ${p.endAtText} ·
                <c:choose>
                    <c:when test="${view.unreviewedCount > 0}">待复核 <b class="num">${view.unreviewedCount}</b> 份</c:when>
                    <c:otherwise>已全部复核</c:otherwise>
                </c:choose>
                <c:if test="${ai && view.aiPendingCount > 0}">（${view.aiPendingCount} 份 AI 建议生成中，<a href="${ctx}/teacher/grading/practice?id=${p.id}" data-reload>刷新</a>）</c:if>
            </p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/teacher/grading"><ui:icon name="chevron-left"/>复核列表</a>
            <c:if test="${ai && view.adoptableCount > 0}">
                <form method="post" action="${ctx}/teacher/grading/adopt-all"
                      data-confirm="将 ${view.adoptableCount} 份未复核的答案按 AI 建议分给分？出分前仍可逐份修改。"><ui:csrf/>
                    <input type="hidden" name="practiceId" value="${p.id}">
                    <button class="btn btn-secondary" type="submit"><ui:icon name="check"/>全部采纳 AI 建议</button>
                </form>
            </c:if>
        </div>
    </header>

    <c:if test="${empty view.groups}">
        <div class="empty">
            <ui:icon name="file-check"/>
            <strong>本练习不含简答题</strong>
            <p>客观题已在交卷时自动判分。</p>
        </div>
    </c:if>

    <c:forEach var="g" items="${view.groups}">
        <c:set var="pq" value="${g.question}"/>
        <c:set var="q" value="${pq.content}"/>
        <section class="panel question" aria-labelledby="g-${pq.seq}">
            <div class="question-meta">
                <span class="q-no" id="g-${pq.seq}">第 ${pq.seq} 题</span>
                <span class="q-type">简答</span>
                <span class="q-path"><c:out value="${q.kpName}"/></span>
                <span class="q-facts">
                    <span><b>${pq.scoreText}</b> 分</span>
                    <span>作答 <b>${g.answers.size()}</b> 份</span>
                    <span>待复核 <b>${g.unreviewedCount}</b> 份</span>
                </span>
            </div>
            <div class="stem rich"><c:out value="${q.stem}"/></div>
            <div class="answer-key">
                <span class="answer-key-label">参考答案</span>
                <span class="answer-key-text rich"><c:out value="${q.answerText}"/></span>
            </div>

            <c:choose>
                <c:when test="${empty g.answers}">
                    <p class="hint">暂无需复核的答案（未作答的按 0 分计）。</p>
                </c:when>
                <c:otherwise>
                    <ol class="grade-list">
                        <c:forEach var="a" items="${g.answers}">
                            <li class="grade-item" id="a-${a.id}">
                                <div class="grade-who">
                                    <strong><c:out value="${a.studentName}"/></strong>
                                    <span><c:out value="${a.studentUsername}"/></span>
                                    <c:choose>
                                        <c:when test="${not a.reviewed}"><span class="chip chip-warn">待复核</span></c:when>
                                        <c:when test="${a.editable}"><span class="chip chip-info">已给分 ${a.finalScoreText}</span></c:when>
                                        <c:otherwise><span class="chip chip-ok">已出分 ${a.finalScoreText}</span></c:otherwise>
                                    </c:choose>
                                </div>
                                <div class="my-answer">
                                    <c:choose>
                                        <c:when test="${empty a.answer}"><span class="muted">未作答</span></c:when>
                                        <c:otherwise><span class="my-answer-text"><c:out value="${a.answer}"/></span></c:otherwise>
                                    </c:choose>
                                </div>

                                <c:if test="${ai}">
                                    <c:choose>
                                        <c:when test="${a.aiStatus == 'DONE'}">
                                            <div class="ai-note">
                                                <div class="ai-note-head">
                                                    <ui:icon name="bot"/><span>AI 建议分</span>
                                                    <span class="ai-score">${a.aiScoreText} / ${pq.scoreText}</span>
                                                    <span class="ai-note-meta">仅供参考</span>
                                                </div>
                                                <c:if test="${not empty a.hitPoints}">
                                                    <div class="ai-points"><span class="muted">已答要点</span>
                                                        <ul><c:forEach var="t" items="${a.hitPoints}"><li><c:out value="${t}"/></li></c:forEach></ul>
                                                    </div>
                                                </c:if>
                                                <c:if test="${not empty a.missingPoints}">
                                                    <div class="ai-points"><span class="muted">缺失或错误要点</span>
                                                        <ul><c:forEach var="t" items="${a.missingPoints}"><li><c:out value="${t}"/></li></c:forEach></ul>
                                                    </div>
                                                </c:if>
                                                <c:if test="${not empty a.aiComment}"><p><c:out value="${a.aiComment}"/></p></c:if>
                                            </div>
                                        </c:when>
                                        <c:when test="${a.aiStatus == 'PENDING' && not a.reviewed}">
                                            <div class="ai-note is-waiting" data-ai-pending><div class="ai-note-head"><ui:icon name="bot"/><span>AI 建议分生成中…</span></div></div>
                                        </c:when>
                                        <c:when test="${not a.reviewed && a.editable}">
                                            <%-- FAILED：生成失败；NONE：AI 开启前交的卷，还没有建议 --%>
                                            <div class="ai-note is-failed">
                                                <div class="ai-note-head"><ui:icon name="bot"/><span>${a.aiStatus == 'FAILED' ? 'AI 建议生成失败' : '暂无 AI 建议'}</span></div>
                                                <form method="post" action="${ctx}/teacher/grading/retry"><ui:csrf/>
                                                    <input type="hidden" name="id" value="${a.id}">
                                                    <input type="hidden" name="practiceId" value="${p.id}">
                                                    <button class="btn btn-ghost btn-sm" type="submit"><ui:icon name="undo-2" cls="icon-sm"/>${a.aiStatus == 'FAILED' ? '重新生成' : '生成 AI 建议'}</button>
                                                </form>
                                            </div>
                                        </c:when>
                                    </c:choose>
                                </c:if>

                                <c:if test="${a.editable}">
                                    <form class="grade-form" method="post" action="${ctx}/teacher/grading/score"><ui:csrf/>
                                        <input type="hidden" name="id" value="${a.id}">
                                        <input type="hidden" name="practiceId" value="${p.id}">
                                        <input type="hidden" name="student" value="<c:out value='${a.studentName}'/>">
                                        <label class="sr-only" for="s-${a.id}">给 <c:out value="${a.studentName}"/> 打分</label>
                                        <input class="input input-score" id="s-${a.id}" name="score" inputmode="decimal" required
                                               value="${a.reviewed ? a.finalScoreText : ''}" placeholder="得分" autocomplete="off">
                                        <span class="grade-full">/ ${pq.scoreText} 分</span>
                                        <button class="btn btn-primary btn-sm" type="submit"><ui:icon name="check" cls="icon-sm"/>${a.reviewed ? '改分' : '给分'}</button>
                                        <c:if test="${a.aiStatus == 'DONE' && not a.reviewed}">
                                            <button class="btn btn-secondary btn-sm" type="submit" name="adopt" value="${a.aiScore}" formnovalidate>采纳 AI 建议（${a.aiScoreText} 分）</button>
                                        </c:if>
                                    </form>
                                </c:if>
                            </li>
                        </c:forEach>
                    </ol>
                </c:otherwise>
            </c:choose>
        </section>
    </c:forEach>
</ui:app>
