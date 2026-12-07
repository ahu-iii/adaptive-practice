<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="s" value="${report.submission}"/>
<%-- 成绩页：判分之后才有红笔。截止前 report.items 里没有标准答案、解析和每题对错（GradingService 就没放进去），这里只显示得分和自己的答案 --%>
<ui:app title="${p.title} · 成绩" active="practices">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1><c:out value="${p.title}"/></h1>
                <span class="chip chip-${s.status.chip}">${s.status.label}</span>
            </div>
            <p class="num"><c:out value="${p.courseName}"/> · ${s.autoSubmitted ? '自动交卷' : '交卷'} ${s.submittedAtText} · 截止 ${p.endAtText}</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/practices"><ui:icon name="chevron-left"/>练习列表</a>
        </div>
    </header>

    <section class="panel result-summary" aria-label="得分">
        <%-- 待复核时标题旁已有状态标签，这里不再重复，也不显示客观题部分分 --%>
        <c:if test="${s.status == 'GRADED'}">
            <div class="result-score">
                <span class="result-score-label">得分</span>
                <span class="score num">${s.totalScoreText} / ${p.totalScoreText}</span>
            </div>
        </c:if>
        <div class="result-facts">
            <c:if test="${s.status == 'PENDING_REVIEW'}">
                <p>简答题复核完成后公布总分。</p>
            </c:if>
            <c:choose>
                <c:when test="${report.revealed}">
                    <p class="result-counts num">
                        <span>答对 <b>${report.correctCount}</b> 题</span>
                        <span>答错 <b>${report.wrongCount}</b> 题</span>
                        <c:if test="${report.pendingCount > 0}"><span>待复核 <b>${report.pendingCount}</b> 题</span></c:if>
                        <c:if test="${report.unansweredCount > 0}"><span>未作答 <b>${report.unansweredCount}</b> 题</span></c:if>
                    </p>
                    <c:if test="${report.wrongCount > 0}"><p class="muted">错题已加入错题本，<a href="${ctx}/student/wrongbook?courseId=${p.courseId}">前往错题本查看</a>。</p></c:if>
                </c:when>
                <c:otherwise>
                    <p class="muted">截止后公布各题对错、答案与解析。</p>
                </c:otherwise>
            </c:choose>
        </div>
    </section>

    <section class="panel" aria-label="答卷">
        <c:if test="${report.revealed && report.wrongCount > 0 && report.correctCount > 0}">
            <div class="panel-header">
                <h2>答卷明细</h2>
                <label class="inline-check">
                    <input type="checkbox" data-wrong-only>
                    <span>仅看错题（${report.wrongCount}）</span>
                </label>
            </div>
        </c:if>
        <ol class="paper">
            <c:forEach var="it" items="${report.items}">
                <li class="question" id="q-${it.seq}" data-correct="${it.correct && !it.pending}">
                    <div class="question-meta">
                        <span class="q-no">第 ${it.seq} 题</span>
                        <span class="q-type">${it.type.label}</span>
                        <span class="q-facts"><span><b>${it.scoreText}</b> 分</span></span>
                    </div>
                    <div class="stem rich"><c:out value="${it.stem}"/></div>

                    <c:choose>
                        <c:when test="${it.type == 'SINGLE' || it.type == 'MULTIPLE' || it.type == 'JUDGE'}">
                            <ui:markedOptions type="${it.type}" options="${it.options}" chosen="${it.chosenKeys}" keys="${it.keyKeys}" revealed="${report.revealed}"/>
                            <c:if test="${empty it.myAnswer}"><p class="muted">未作答</p></c:if>
                        </c:when>
                        <c:otherwise>
                            <div class="my-answer">
                                <span class="answer-key-label">我的答案</span>
                                <c:choose>
                                    <c:when test="${empty it.myAnswer}"><span class="muted">未作答</span></c:when>
                                    <c:otherwise><span class="my-answer-text"><c:out value="${it.myAnswerText}"/></span></c:otherwise>
                                </c:choose>
                            </div>
                        </c:otherwise>
                    </c:choose>

                    <c:choose>
                        <c:when test="${report.revealed}">
                            <div class="analysis">
                                <div class="verdict">
                                    <c:choose>
                                        <c:when test="${it.pending}"><span class="chip chip-warn">待复核</span></c:when>
                                        <c:when test="${it.correct}"><span class="verdict-right">回答正确</span></c:when>
                                        <c:when test="${it.partial}"><span class="verdict-wrong">部分正确</span></c:when>
                                        <c:otherwise><span class="verdict-wrong">${empty it.myAnswer ? '未作答' : '回答错误'}</span></c:otherwise>
                                    </c:choose>
                                    <c:if test="${not it.pending}"><span class="score num result-item-score">${it.gotScoreText} / ${it.scoreText}</span></c:if>
                                </div>
                                <div class="answer-key">
                                    <span class="answer-key-label">${it.type == 'SHORT' ? '参考答案' : '正确答案'}</span>
                                    <span class="answer-key-text rich"><c:out value="${it.answerKeyText}"/></span>
                                </div>
                                <c:if test="${not empty it.analysis}"><div>解析：<span class="rich"><c:out value="${it.analysis}"/></span></div></c:if>
                            </div>
                        </c:when>
                        <c:when test="${it.pending}">
                            <p class="hint">待教师复核</p>
                        </c:when>
                    </c:choose>
                </li>
            </c:forEach>
        </ol>
    </section>
</ui:app>
