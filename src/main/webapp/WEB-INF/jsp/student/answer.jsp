<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="total" value="${fn:length(sheet.questions)}"/>
<%-- 作答页：题目来自试卷快照，sheet.questions 是不含答案和解析的 PaperQuestion。作答过程中页面上不出现红笔 --%>
<%-- web.xml 开了 trim-directive-whitespaces：两个 EL 之间只有空白会被删掉，所以 ' checked'、' disabled' 自带前导空格 --%>
<ui:app title="${p.title}" active="practices" script="answer">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1><c:out value="${p.title}"/></h1>
                <span class="chip chip-${sheet.submission.status.chip}">${sheet.submission.status.label}</span>
            </div>
            <p class="num"><c:out value="${p.courseName}"/> · ${total} 题 · 总分 ${p.totalScoreText} · 截止 ${p.endAtText}</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/practices"><ui:icon name="chevron-left"/>练习列表</a>
        </div>
    </header>

    <c:if test="${not sheet.editable}">
        <div class="alert alert-info" role="status">
            <ui:icon name="info"/>
            <span>已到截止时间，答案已锁定。系统将在一分钟内自动交卷，随后跳转到成绩页。</span>
        </div>
    </c:if>
    <noscript>
        <div class="alert alert-error" role="alert">
            <ui:icon name="circle-alert"/>
            <span>自动保存需要 JavaScript，请启用后刷新页面，否则答案无法保存。</span>
        </div>
    </noscript>

    <div class="answer-layout" id="answer" data-practice-id="${p.id}" data-submission-id="${sheet.submission.id}" data-save-url="${ctx}/student/practices/save"
         data-submit-url="${ctx}/student/practices/submit"
         data-remaining="${sheet.remainingSeconds}" data-editable="${sheet.editable}">
        <section class="panel answer-main" aria-label="试题">
            <ol class="paper answer-paper">
                <c:forEach var="q" items="${sheet.questions}" varStatus="st">
                    <li class="question" id="q-${q.seq}" data-seq="${q.seq}" data-qid="${q.questionId}" data-type="${q.type}">
                        <div class="question-meta">
                            <span class="q-no">第 ${q.seq} 题</span>
                            <span class="q-type">${q.type.label}</span>
                            <span class="q-facts"><span><b>${q.scoreText}</b> 分</span></span>
                        </div>
                        <div class="stem rich" id="stem-${q.seq}"><c:out value="${q.stem}"/></div>

                        <ui:answerFields q="${q}" name="q${q.questionId}" editable="${sheet.editable}" labelledby="stem-${q.seq}"/>
                        <c:if test="${q.type == 'MULTIPLE'}"><p class="hint">全部选对得满分，少选得一半分，错选不得分。</p></c:if>

                        <div class="answer-nav" hidden>
                            <button class="btn btn-secondary" type="button" data-go="prev" ${st.first ? 'disabled' : ''}><ui:icon name="chevron-left"/>上一题</button>
                            <c:choose>
                                <c:when test="${st.last && sheet.editable}">
                                    <button class="btn btn-primary" type="button" data-submit-paper><ui:icon name="send" cls="icon-sm"/>交卷</button>
                                </c:when>
                                <c:otherwise>
                                    <button class="btn btn-secondary" type="button" data-go="next" ${st.last ? 'disabled' : ''}>下一题<ui:icon name="chevron-right"/></button>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </li>
                </c:forEach>
            </ol>
        </section>

        <aside class="panel answer-side" aria-label="作答进度">
            <div class="countdown" id="countdown">
                <span class="countdown-label"><ui:icon name="timer" cls="icon-sm"/>剩余时间</span>
                <strong class="countdown-value num" id="countdown-value" role="timer" aria-live="off">--:--:--</strong>
            </div>
            <div class="save-row">
                <p class="save-status" id="save-status" role="status" aria-live="polite">
                    ${sheet.editable ? '每 30 秒及切换题目时自动保存' : '答案已锁定'}
                </p>
                <c:if test="${sheet.editable}">
                    <button class="btn btn-secondary btn-sm" type="button" id="save-now"><ui:icon name="save" cls="icon-sm"/>立即保存</button>
                </c:if>
            </div>
            <div class="sheet-head">
                <h2>答题卡</h2>
                <button class="btn btn-ghost btn-sm sheet-jump" type="button" id="jump-unanswered" hidden>跳至未答</button>
                <span class="muted num">已答 <b id="answered-count">${sheet.answeredCount}</b> / ${total}</span>
            </div>
            <nav class="answer-sheet" aria-label="题号">
                <c:forEach var="q" items="${sheet.questions}">
                    <a class="sheet-item num ${q.answered ? 'is-answered' : ''}" href="#q-${q.seq}" data-seq="${q.seq}"
                       aria-label="第 ${q.seq} 题，${q.type.label}，${q.answered ? '已答' : '未答'}">${q.seq}</a>
                </c:forEach>
            </nav>
            <p class="hint">深色为已作答。截止时未交卷的答卷将自动提交。</p>
            <c:if test="${sheet.editable}">
                <button class="btn btn-primary btn-block" type="button" id="submit-paper"><ui:icon name="send" cls="icon-sm"/>交卷</button>
            </c:if>
        </aside>
    </div>
</ui:app>
