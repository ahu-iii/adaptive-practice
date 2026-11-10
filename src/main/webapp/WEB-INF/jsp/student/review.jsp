<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="next" value="${queue.next}"/>
<%-- 今日复习：一次一题。要作答的题答案已在 WrongBookService 里清掉；提交后跳到 ?result=复习记录 id，上面显示批改结果，下面接着下一题 --%>
<ui:app title="今日复习" active="review">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1>今日复习</h1>
                <ui:help label="复习规则"><p>错题按 1、2、4、7、15 天的间隔复习。答对进入下一阶段，连续答对 3 次即为掌握；答错回到第 1 阶段，次日复习。</p></ui:help>
            </div>
            <c:if test="${queue.remaining > 0}"><p>还剩 <b class="num">${queue.remaining}</b> 道</p></c:if>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/wrongbook"><ui:icon name="notebook-pen"/>错题本</a>
        </div>
    </header>

    <c:if test="${not empty result}">
        <c:set var="w" value="${result.item}"/>
        <c:set var="q" value="${w.question}"/>
        <section class="panel question" aria-label="上一题的批改结果">
            <div class="question-meta">
                <span class="q-type">${q.type.label}</span>
                <span class="q-path"><c:out value="${w.courseName}"/><span class="sep">/</span><c:out value="${q.kpName}"/></span>
            </div>
            <div class="stem rich"><c:out value="${q.stem}"/></div>
            <c:choose>
                <c:when test="${q.type.choice || q.type == 'JUDGE'}">
                    <ui:markedOptions type="${q.type}" options="${q.options}" chosen="${result.chosenKeys}" keys="${result.keyKeys}" revealed="${not w.locked}"/>
                </c:when>
                <c:otherwise>
                    <div class="my-answer">
                        <span class="answer-key-label">你的答案</span>
                        <c:choose>
                            <c:when test="${result.gaveUp}"><span class="muted">没有作答</span></c:when>
                            <c:otherwise><span class="my-answer-text"><c:out value="${result.myAnswerText}"/></span></c:otherwise>
                        </c:choose>
                    </div>
                </c:otherwise>
            </c:choose>
            <div class="analysis">
                <div class="verdict">
                    <c:choose>
                        <c:when test="${result.correct}"><span class="verdict-right">${q.type == 'SHORT' ? '自评正确' : '回答正确'}</span></c:when>
                        <c:when test="${result.gaveUp}"><span class="verdict-wrong">已跳过</span></c:when>
                        <c:otherwise><span class="verdict-wrong">${q.type == 'SHORT' ? '自评错误' : '回答错误'}</span></c:otherwise>
                    </c:choose>
                </div>
                <c:if test="${not w.locked}">
                    <div class="answer-key">
                        <span class="answer-key-label">${q.type == 'SHORT' ? '参考答案' : '正确答案'}</span>
                        <span class="answer-key-text rich"><c:out value="${q.answerText}"/></span>
                    </div>
                    <c:if test="${not empty q.analysis}"><div>解析：<span class="rich"><c:out value="${q.analysis}"/></span></div></c:if>
                </c:if>
                <p class="muted">${result.progressText}</p>
            </div>
        </section>
    </c:if>

    <c:choose>
        <c:when test="${not empty next}">
            <c:set var="q" value="${next.question}"/>
            <section class="panel question" aria-label="复习题">
                <div class="question-meta">
                    <span class="q-type">${q.type.label}</span>
                    <span class="q-path"><c:out value="${next.courseName}"/><span class="sep">/</span><c:out value="${q.kpName}"/></span>
                    <span class="q-facts">
                        <span>错 <b>${next.wrongCount}</b> 次</span>
                        <c:if test="${next.correctStreak > 0}"><span>连续答对 <b>${next.correctStreak}</b> 次</span></c:if>
                    </span>
                </div>
                <div class="stem rich" id="review-stem"><c:out value="${q.stem}"/></div>
                <form class="review-form" method="post" action="${ctx}/student/review"><ui:csrf/>
                    <input type="hidden" name="id" value="${next.id}">
                    <ui:answerFields q="${queue.paper}" name="answer" editable="${true}" labelledby="review-stem"/>
                    <c:choose>
                        <%-- 简答题没法自动判对错：写完后展开参考答案，自己判断答对没有 --%>
                        <c:when test="${q.type == 'SHORT'}">
                            <details class="disclosure">
                                <summary><ui:icon name="chevron-right" cls="icon-sm"/>对照参考答案</summary>
                                <div class="analysis">
                                    <div class="answer-key">
                                        <span class="answer-key-label">参考答案</span>
                                        <span class="answer-key-text rich"><c:out value="${queue.reference}"/></span>
                                    </div>
                                    <p class="muted">答出全部要点即为正确。</p>
                                    <div class="form-actions">
                                        <button class="btn btn-primary" type="submit" name="selfcheck" value="right"><ui:icon name="check" cls="icon-sm"/>判为正确</button>
                                        <button class="btn btn-secondary" type="submit" name="selfcheck" value="wrong"><ui:icon name="x" cls="icon-sm"/>判为错误</button>
                                    </div>
                                </div>
                            </details>
                            <div class="form-actions">
                                <button class="btn btn-ghost btn-flush" type="submit" name="giveup" value="1" formnovalidate>跳过并查看答案</button>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="form-actions">
                                <button class="btn btn-primary" type="submit"><ui:icon name="send" cls="icon-sm"/>提交答案</button>
                                <button class="btn btn-ghost" type="submit" name="giveup" value="1" formnovalidate>跳过并查看答案</button>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </form>
            </section>
        </c:when>
        <c:otherwise>
            <div class="empty">
                <ui:icon name="calendar-clock"/>
                <strong>${empty result ? '今日无待复习题目' : '今日复习已完成'}</strong>
                <p>
                    <c:choose>
                        <c:when test="${not empty queue.nextReviewText}">下次复习：${queue.nextReviewText}。</c:when>
                        <c:otherwise>练习中答错的题目将于次日起在此复习。</c:otherwise>
                    </c:choose>
                    <c:if test="${queue.lockedCount > 0}">另有 ${queue.lockedCount} 道题所在练习尚未截止，截止后复习。</c:if>
                </p>
            </div>
        </c:otherwise>
    </c:choose>
</ui:app>
