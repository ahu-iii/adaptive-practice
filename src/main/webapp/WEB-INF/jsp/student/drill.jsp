<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<%-- 专项练习：一次一题，和今日复习同一套作答控件和批改痕迹。要作答的题答案已在 DrillService 里清掉；
     提交后跳到 ?result=记录 id，上面显示批改结果，下面接着下一题；做完显示本轮小结 --%>
<ui:app title="专项练习" active="mastery">
    <header class="page-header">
        <div>
            <h1>专项练习：<c:out value="${drill.kpName}"/></h1>
            <p><c:out value="${drill.courseName}"/> · 共 ${drill.total} 道<c:if test="${not empty current}">，现在是第 <b class="num">${drill.position}</b> 道</c:if></p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/mastery?courseId=${drill.courseId}"><ui:icon name="gauge"/>回到掌握度</a>
        </div>
    </header>

    <c:if test="${not empty result}">
        <c:set var="q" value="${result.question}"/>
        <section class="panel question" aria-label="上一题的批改结果">
            <div class="question-meta">
                <span>刚才这题</span>
                <span><c:out value="${q.kpName}"/></span>
                <span>${q.type.label}</span>
                <span>难度 ${q.difficultyLabel}</span>
            </div>
            <div class="stem rich"><c:out value="${q.stem}"/></div>
            <c:choose>
                <c:when test="${q.type.choice || q.type == 'JUDGE'}">
                    <ui:markedOptions type="${q.type}" options="${q.options}" chosen="${result.chosenKeys}" keys="${result.keyKeys}" revealed="${result.revealed}"/>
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
                        <c:when test="${result.correct}"><span class="verdict-right">回答正确</span></c:when>
                        <c:when test="${result.gaveUp}"><span class="verdict-wrong">不会</span></c:when>
                        <c:otherwise><span class="verdict-wrong">回答错误</span></c:otherwise>
                    </c:choose>
                </div>
                <c:choose>
                    <c:when test="${result.revealed}">
                        <div class="answer-key">
                            <span class="answer-key-label">正确答案</span>
                            <span class="answer-key-text rich"><c:out value="${q.answerText}"/></span>
                        </div>
                        <c:if test="${not empty q.analysis}"><div>解析：<span class="rich"><c:out value="${q.analysis}"/></span></div></c:if>
                    </c:when>
                    <c:otherwise>
                        <p class="muted"><ui:icon name="lock" cls="icon-sm"/> 这道题刚被放进还没截止的练习，截止后再看答案和解析。</p>
                    </c:otherwise>
                </c:choose>
                <c:if test="${not result.correct}"><p class="muted">这道题已经收进错题本，明天开始复习。</p></c:if>
            </div>
        </section>
    </c:if>

    <c:choose>
        <c:when test="${not empty current}">
            <c:set var="q" value="${current.question}"/>
            <section class="panel question" aria-label="专项练习题">
                <div class="question-meta">
                    <span>第 <b>${drill.position}</b> / ${drill.total} 题</span>
                    <span><c:out value="${q.kpName}"/></span>
                    <span>${q.type.label}</span>
                    <span>难度 ${q.difficultyLabel}</span>
                </div>
                <div class="stem rich" id="drill-stem"><c:out value="${q.stem}"/></div>
                <form class="review-form" method="post" action="${ctx}/student/drill"><ui:csrf/>
                    <input type="hidden" name="questionId" value="${q.id}">
                    <ui:answerFields q="${current.paper}" name="answer" editable="${true}" labelledby="drill-stem"/>
                    <div class="form-actions">
                        <button class="btn btn-primary" type="submit"><ui:icon name="send" cls="icon-sm"/>提交答案</button>
                        <button class="btn btn-ghost" type="submit" name="giveup" value="1" formnovalidate>不会，看答案</button>
                    </div>
                </form>
            </section>
        </c:when>
        <c:otherwise>
            <section class="panel" aria-labelledby="summary-title">
                <div class="panel-header">
                    <h2 id="summary-title">这一轮做完了</h2>
                </div>
                <div class="result-summary">
                    <div class="result-score">
                        <span class="result-score-label">答对</span>
                        <strong class="score num">${drill.correct} / ${drill.answered}</strong>
                    </div>
                    <div class="result-facts">
                        <p class="result-counts num">
                            <span>答错 <b>${drill.answered - drill.correct}</b> 道，已收进错题本</span>
                            <c:if test="${drill.skipped > 0}"><span>跳过 <b>${drill.skipped}</b> 道（练习途中被放进了没截止的练习）</span></c:if>
                        </p>
                        <p class="muted">掌握度已经按这一轮的结果更新。</p>
                    </div>
                </div>
                <div class="table-wrap">
                    <table class="table table-compact">
                        <thead><tr><th class="col-center">题号</th><th class="col-title">题目</th><th class="col-center">结果</th></tr></thead>
                        <tbody>
                        <c:forEach var="item" items="${summary}">
                            <tr>
                                <td class="col-center">${item.seq}</td>
                                <td class="col-title"><span class="stem-cell rich-inline"><c:out value="${item.stem}"/></span><div class="cell-sub">${item.type.label}</div></td>
                                <td class="col-center">
                                    <c:choose>
                                        <c:when test="${empty item.correct}"><span class="muted">跳过</span></c:when>
                                        <c:when test="${item.correct}"><span class="verdict verdict-right">对</span></c:when>
                                        <c:otherwise><span class="verdict verdict-wrong">错</span></c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
                <form class="form-actions" method="post" action="${ctx}/student/drill/start"><ui:csrf/>
                    <input type="hidden" name="courseId" value="${drill.courseId}">
                    <input type="hidden" name="kpId" value="${drill.kpId}">
                    <button class="btn btn-primary" type="submit"><ui:icon name="shuffle" cls="icon-sm"/>再练一轮</button>
                    <c:if test="${drill.answered > drill.correct}">
                        <a class="btn btn-secondary" href="${ctx}/student/wrongbook?courseId=${drill.courseId}"><ui:icon name="notebook-pen" cls="icon-sm"/>去错题本</a>
                    </c:if>
                    <a class="btn btn-ghost" href="${ctx}/student/mastery?courseId=${drill.courseId}">回到掌握度</a>
                </form>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
