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
            <p class="num"><c:out value="${p.courseName}"/> · 共 ${total} 题，总分 ${p.totalScoreText} 分 · ${p.endAtText} 截止</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/practices"><ui:icon name="chevron-left"/>返回练习列表</a>
        </div>
    </header>

    <c:if test="${not sheet.editable}">
        <div class="alert alert-info" role="status">
            <ui:icon name="info"/>
            <span>已到截止时间，答案不能再修改。下面是你保存过的答案，系统会在一分钟内自动交卷，交卷后本页自动打开成绩页。</span>
        </div>
    </c:if>
    <noscript>
        <div class="alert alert-error" role="alert">
            <ui:icon name="circle-alert"/>
            <span>答案要靠浏览器脚本自动保存。请开启 JavaScript 后刷新页面，否则填写的内容不会被保存。</span>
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
                            <span>第 <b>${q.seq} / ${total}</b> 题</span>
                            <span>${q.type.label}</span>
                            <span><b>${q.scoreText}</b> 分</span>
                        </div>
                        <p class="stem" id="stem-${q.seq}"><c:out value="${q.stem}"/></p>

                        <c:choose>
                            <c:when test="${q.type == 'SINGLE' || q.type == 'MULTIPLE'}">
                                <div class="options" role="${q.type == 'SINGLE' ? 'radiogroup' : 'group'}" aria-labelledby="stem-${q.seq}">
                                    <c:forEach var="o" items="${q.options}">
                                        <label class="option">
                                            <input type="${q.type == 'SINGLE' ? 'radio' : 'checkbox'}" name="q${q.questionId}" value="${o.key}"
                                                ${q.chosenKeys.contains(o.key) ? ' checked' : ''}${sheet.editable ? '' : ' disabled'}>
                                            <span class="option-letter">${o.key}.</span>
                                            <span class="option-text"><c:out value="${o.text}"/></span>
                                        </label>
                                    </c:forEach>
                                </div>
                                <c:if test="${q.type == 'MULTIPLE'}"><p class="hint">多选题：全部选对得满分，少选得一半，选错不得分。</p></c:if>
                            </c:when>
                            <c:when test="${q.type == 'JUDGE'}">
                                <div class="options options-judge" role="radiogroup" aria-labelledby="stem-${q.seq}">
                                    <label class="option">
                                        <input type="radio" name="q${q.questionId}" value="T" ${q.chosenKeys.contains('T') ? ' checked' : ''}${sheet.editable ? '' : ' disabled'}>
                                        <span class="option-text">对</span>
                                    </label>
                                    <label class="option">
                                        <input type="radio" name="q${q.questionId}" value="F" ${q.chosenKeys.contains('F') ? ' checked' : ''}${sheet.editable ? '' : ' disabled'}>
                                        <span class="option-text">错</span>
                                    </label>
                                </div>
                            </c:when>
                            <c:when test="${q.type == 'BLANK'}">
                                <div class="blank-list">
                                    <c:forEach var="b" items="${q.blankAnswers}" varStatus="bs">
                                        <div class="field">
                                            <label for="q${q.questionId}-${bs.index}">第 ${bs.count} 空</label>
                                            <input class="input input-song" id="q${q.questionId}-${bs.index}" name="q${q.questionId}"
                                                   value="${fn:escapeXml(b)}" maxlength="200" autocomplete="off" spellcheck="false"
                                                ${sheet.editable ? '' : 'disabled'}>
                                        </div>
                                    </c:forEach>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="field">
                                    <label for="q${q.questionId}">你的回答</label>
                                    <textarea class="textarea textarea-song textarea-answer" id="q${q.questionId}" name="q${q.questionId}"
                                              maxlength="5000" aria-describedby="q${q.questionId}-count" ${sheet.editable ? '' : 'disabled'}><c:out value="${q.answer}"/></textarea>
                                    <p class="hint num" id="q${q.questionId}-count" data-count-for="q${q.questionId}">最多 5000 字</p>
                                </div>
                            </c:otherwise>
                        </c:choose>

                        <div class="answer-nav" hidden>
                            <button class="btn btn-secondary" type="button" data-go="prev" ${st.first ? 'disabled' : ''}><ui:icon name="chevron-left"/>上一题</button>
                            <button class="btn btn-secondary" type="button" data-go="next" ${st.last ? 'disabled' : ''}>下一题<ui:icon name="chevron-right"/></button>
                        </div>
                    </li>
                </c:forEach>
            </ol>
        </section>

        <aside class="panel answer-side" aria-label="作答进度">
            <div class="countdown" id="countdown">
                <span class="countdown-label"><ui:icon name="timer" cls="icon-sm"/>距离截止</span>
                <strong class="countdown-value num" id="countdown-value" role="timer" aria-live="off">--:--:--</strong>
            </div>
            <div class="save-row">
                <p class="save-status" id="save-status" role="status" aria-live="polite">
                    ${sheet.editable ? '答案每 30 秒和切换题目时自动保存' : '答案已锁定'}
                </p>
                <c:if test="${sheet.editable}">
                    <button class="btn btn-secondary btn-sm" type="button" id="save-now"><ui:icon name="save" cls="icon-sm"/>立即保存</button>
                </c:if>
            </div>
            <div class="sheet-head">
                <h2>答题卡</h2>
                <span class="muted num">已答 <b id="answered-count">${sheet.answeredCount}</b> / ${total}</span>
            </div>
            <nav class="answer-sheet" aria-label="题号">
                <c:forEach var="q" items="${sheet.questions}">
                    <a class="sheet-item num ${q.answered ? 'is-answered' : ''}" href="#q-${q.seq}" data-seq="${q.seq}"
                       aria-label="第 ${q.seq} 题，${q.type.label}，${q.answered ? '已答' : '未答'}">${q.seq}</a>
                </c:forEach>
            </nav>
            <p class="hint">深色格子是已作答的题。到截止时间还没交卷的，系统会自动交卷。</p>
            <c:if test="${sheet.editable}">
                <button class="btn btn-primary btn-block" type="button" id="submit-paper"><ui:icon name="send" cls="icon-sm"/>交卷</button>
            </c:if>
        </aside>
    </div>
</ui:app>
