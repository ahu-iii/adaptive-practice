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
            <p class="num"><c:out value="${p.courseName}"/> · ${s.submittedAtText}${s.autoSubmitted ? ' 截止时自动交卷' : ' 交卷'} · 截止时间 ${p.endAtText}</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/practices"><ui:icon name="chevron-left"/>返回练习列表</a>
        </div>
    </header>

    <section class="panel result-summary" aria-label="得分">
        <div class="result-score">
            <c:choose>
                <c:when test="${s.status == 'GRADED'}">
                    <span class="result-score-label">得分</span>
                    <span class="score num">${s.totalScoreText} / ${p.totalScoreText}</span>
                </c:when>
                <c:otherwise>
                    <span class="result-score-label">客观题得分</span>
                    <span class="score num">${s.objectiveScoreText}</span>
                </c:otherwise>
            </c:choose>
        </div>
        <div class="result-facts">
            <c:if test="${s.status == 'PENDING_REVIEW'}">
                <p>试卷里有简答题，老师复核后给出总分。</p>
            </c:if>
            <c:choose>
                <c:when test="${report.revealed}">
                    <p class="result-counts num">
                        <span>答对 <b>${report.correctCount}</b> 题</span>
                        <span>答错 <b>${report.wrongCount}</b> 题</span>
                        <c:if test="${report.pendingCount > 0}"><span>待复核 <b>${report.pendingCount}</b> 题</span></c:if>
                        <c:if test="${report.unansweredCount > 0}"><span>其中未作答 <b>${report.unansweredCount}</b> 题</span></c:if>
                    </p>
                    <c:if test="${report.wrongCount > 0}"><p class="muted">做错的题已经收进错题本，明天开始安排复习。</p></c:if>
                </c:when>
                <c:otherwise>
                    <p class="muted">${p.endAtText} 截止后，可以在这里看到每题对错、标准答案和解析。</p>
                </c:otherwise>
            </c:choose>
        </div>
    </section>

    <section class="panel" aria-label="答卷">
        <ol class="paper">
            <c:forEach var="it" items="${report.items}">
                <li class="question" id="q-${it.seq}">
                    <div class="question-meta">
                        <span>第 <b>${it.seq}</b> 题</span>
                        <span>${it.type.label}</span>
                        <span><b>${it.scoreText}</b> 分</span>
                    </div>
                    <p class="stem"><c:out value="${it.stem}"/></p>

                    <c:choose>
                        <c:when test="${it.type == 'SINGLE' || it.type == 'MULTIPLE' || it.type == 'JUDGE'}">
                            <c:choose>
                                <c:when test="${it.type == 'JUDGE'}">
                                    <c:set var="opts" value="${['T', 'F']}"/>
                                </c:when>
                                <c:otherwise>
                                    <c:set var="opts" value="${it.options}"/>
                                </c:otherwise>
                            </c:choose>
                            <ul class="options">
                                <c:forEach var="o" items="${opts}">
                                    <c:set var="key" value="${it.type == 'JUDGE' ? o : o.key}"/>
                                    <c:set var="chosen" value="${it.chosenKeys.contains(key)}"/>
                                    <c:set var="right" value="${it.keyKeys.contains(key)}"/>
                                    <li class="option${chosen ? ' is-chosen' : ''}">
                                        <c:choose>
                                            <c:when test="${it.type == 'JUDGE'}">
                                                <span class="option-text">${key == 'T' ? '对' : '错'}</span>
                                            </c:when>
                                            <c:otherwise>
                                                <span class="option-letter">${key}.<c:if test="${report.revealed && chosen && !right}"><svg class="pen-circle" aria-hidden="true"><use href="${ctx}/static/icons/sprite.svg?v=${assetVersion}#pen-circle"/></svg></c:if></span>
                                                <span class="option-text"><c:out value="${o.text}"/></span>
                                            </c:otherwise>
                                        </c:choose>
                                        <c:if test="${chosen}"><span class="option-tag">你的选择</span></c:if>
                                        <c:if test="${report.revealed && chosen && !right}"><svg class="pen-mark" role="img" aria-label="选错"><use href="${ctx}/static/icons/sprite.svg?v=${assetVersion}#pen-cross"/></svg></c:if>
                                        <c:if test="${report.revealed && right}"><svg class="pen-mark" role="img" aria-label="正确答案"><use href="${ctx}/static/icons/sprite.svg?v=${assetVersion}#pen-check"/></svg></c:if>
                                    </li>
                                </c:forEach>
                            </ul>
                            <c:if test="${empty it.myAnswer}"><p class="muted">这题没有作答。</p></c:if>
                        </c:when>
                        <c:otherwise>
                            <div class="my-answer">
                                <span class="answer-key-label">你的答案</span>
                                <c:choose>
                                    <c:when test="${empty it.myAnswer}"><span class="muted">没有作答</span></c:when>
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
                                        <c:when test="${it.pending}"><span class="chip chip-warn">等待老师复核</span></c:when>
                                        <c:when test="${it.correct}"><span class="verdict-right">回答正确</span></c:when>
                                        <c:when test="${it.partial}"><span class="verdict-wrong">部分正确</span></c:when>
                                        <c:otherwise><span class="verdict-wrong">${empty it.myAnswer ? '未作答' : '回答错误'}</span></c:otherwise>
                                    </c:choose>
                                    <c:if test="${not it.pending}"><span class="score num result-item-score">${it.gotScoreText} / ${it.scoreText}</span></c:if>
                                </div>
                                <div class="answer-key">
                                    <span class="answer-key-label">${it.type == 'SHORT' ? '参考答案' : '正确答案'}</span>
                                    <span class="answer-key-text"><c:out value="${it.answerKeyText}"/></span>
                                </div>
                                <c:if test="${not empty it.analysis}"><p>解析：<c:out value="${it.analysis}"/></p></c:if>
                            </div>
                        </c:when>
                        <c:when test="${it.pending}">
                            <p class="hint">简答题等老师复核后给分。</p>
                        </c:when>
                    </c:choose>
                </li>
            </c:forEach>
        </ol>
    </section>
</ui:app>
