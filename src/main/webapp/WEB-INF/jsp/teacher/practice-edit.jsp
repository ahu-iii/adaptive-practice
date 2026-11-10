<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="draft" value="${p.status == 'DRAFT'}"/>
<ui:app title="${p.title}" active="practices">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1><c:out value="${p.title}"/></h1>
                <span class="chip chip-${p.status.chip}">${p.status.label}</span>
                <c:if test="${not empty p.phaseHint}"><span class="muted">${p.phaseHint}</span></c:if>
            </div>
            <p>
                <c:out value="${p.courseName}"/> · ${p.startAtText} 至 ${p.endAtText}
                <c:if test="${not draft}"> · 发布于 ${p.publishedAtText}</c:if>
            </p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/teacher/practices?courseId=${p.courseId}#p-${p.id}"><ui:icon name="chevron-left"/>练习列表</a>
            <c:choose>
                <c:when test="${draft}">
                    <form method="post" action="${ctx}/teacher/practices/delete" data-confirm="确定删除这份草稿吗？试卷里的题会一起移除（题库里的题不受影响）。"><ui:csrf/>
                        <input type="hidden" name="id" value="${p.id}">
                        <button class="btn btn-ghost is-danger" type="submit"><ui:icon name="trash-2"/>删除草稿</button>
                    </form>
                    <form method="post" action="${ctx}/teacher/practices/publish"
                          data-confirm="发布后选课学生就能看到并作答。题目内容会存一份快照，之后在题库里改题不影响这次练习。确定发布吗？"><ui:csrf/>
                        <input type="hidden" name="id" value="${p.id}">
                        <button class="btn btn-primary" type="submit"><ui:icon name="send"/>发布练习</button>
                    </form>
                </c:when>
                <c:when test="${p.withdrawable}">
                    <form method="post" action="${ctx}/teacher/practices/withdraw"
                          data-confirm="撤回后学生暂时看不到这次练习，试卷可以重新修改，之后再发布。确定撤回吗？"><ui:csrf/>
                        <input type="hidden" name="id" value="${p.id}">
                        <button class="btn btn-secondary" type="submit"><ui:icon name="undo-2"/>撤回为草稿</button>
                    </form>
                </c:when>
                <c:when test="${p.status == 'PUBLISHED'}">
                    <span class="btn btn-secondary" aria-disabled="true" title="已有 ${p.startedCount} 名学生开始作答，不能撤回"><ui:icon name="undo-2"/>撤回为草稿</span>
                </c:when>
            </c:choose>
        </div>
    </header>

    <c:choose>
        <c:when test="${draft}">
            <section class="panel" aria-labelledby="info-title">
                <div class="panel-header">
                    <h2 id="info-title">基本信息</h2>
                </div>
                <form class="form" method="post" action="${ctx}/teacher/practices/info" novalidate><ui:csrf/>
                    <c:if test="${not empty infoError}">
                        <div class="alert alert-error" role="alert"><ui:icon name="circle-alert"/><span><c:out value="${infoError}"/></span></div>
                    </c:if>
                    <input type="hidden" name="id" value="${p.id}">
                    <div class="field-row field-row-info">
                        <div class="field">
                            <label for="title">标题</label>
                            <input class="input" id="title" name="title" maxlength="200" value="<c:out value='${p.title}'/>">
                        </div>
                        <div class="field">
                            <label for="startAt">开始时间</label>
                            <input class="input" type="datetime-local" id="startAt" name="startAt" value="${p.startAtInput}">
                        </div>
                        <div class="field">
                            <label for="endAt">截止时间</label>
                            <input class="input" type="datetime-local" id="endAt" name="endAt" value="${p.endAtInput}">
                        </div>
                    </div>
                    <div class="form-actions">
                        <button class="btn btn-secondary" type="submit">保存基本信息</button>
                    </div>
                </form>
            </section>

            <section class="panel" id="paper" aria-labelledby="paper-title">
                <div class="panel-header">
                    <div>
                        <h2 id="paper-title">试卷</h2>
                        <p class="num">共 ${fn:length(rows)} 题，总分 ${p.totalScoreText} 分 · 发布时存快照，之后改题库不影响这份试卷</p>
                    </div>
                    <div class="page-actions">
                        <a class="btn btn-secondary" href="${ctx}/teacher/practices/pick?id=${p.id}"><ui:icon name="list-plus"/>从题库挑选</a>
                        <a class="btn btn-secondary" href="${ctx}/teacher/practices/random?id=${p.id}"><ui:icon name="shuffle"/>随机抽题</a>
                    </div>
                </div>

                <c:choose>
                    <c:when test="${empty rows}">
                        <div class="empty">
                            <ui:icon name="inbox"/>
                            <strong>试卷里还没有题</strong>
                            <p>从题库里逐题挑选，或者按“知识点 + 难度 + 数量”随机抽题。两种方式可以混用，加进来的题排在最后。</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <form id="scores-form" method="post" action="${ctx}/teacher/practices/scores"><ui:csrf/>
                            <input type="hidden" name="id" value="${p.id}">
                        </form>
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="num">题号</th>
                                    <th>题目</th>
                                    <th>题型</th>
                                    <th>分值</th>
                                    <th><span class="sr-only">操作</span></th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="r" items="${rows}" varStatus="st">
                                    <tr id="pq-${r.seq}">
                                        <td class="num">${r.seq}</td>
                                        <td>
                                            <span class="stem-cell rich-inline"><c:out value="${r.content.stem}"/></span>
                                            <div class="cell-sub">
                                                <c:out value="${r.content.kpName}"/> · ${r.content.difficultyLabel}
                                                <c:if test="${r.unavailable}"> · <span class="chip chip-${r.liveStatus.chip}">题库中${r.liveStatus.label}</span></c:if>
                                            </div>
                                        </td>
                                        <td class="cell-nowrap">${r.content.type.label}</td>
                                        <td>
                                            <label class="sr-only" for="score${r.seq}">第 ${r.seq} 题分值</label>
                                            <input class="input input-score num" id="score${r.seq}" name="score${r.seq}" form="scores-form"
                                                   inputmode="decimal" value="${r.scoreText}">
                                        </td>
                                        <td>
                                            <div class="row-actions is-nowrap">
                                                <form method="post" action="${ctx}/teacher/practices/move"><ui:csrf/>
                                                    <input type="hidden" name="id" value="${p.id}">
                                                    <input type="hidden" name="seq" value="${r.seq}">
                                                    <button class="btn btn-ghost btn-sm btn-icon" type="submit" name="dir" value="up" ${st.first ? 'disabled' : ''} aria-label="第 ${r.seq} 题上移" title="上移"><ui:icon name="arrow-up" cls="icon-sm"/></button>
                                                    <button class="btn btn-ghost btn-sm btn-icon" type="submit" name="dir" value="down" ${st.last ? 'disabled' : ''} aria-label="第 ${r.seq} 题下移" title="下移"><ui:icon name="arrow-down" cls="icon-sm"/></button>
                                                </form>
                                                <form method="post" action="${ctx}/teacher/practices/remove"><ui:csrf/>
                                                    <input type="hidden" name="id" value="${p.id}">
                                                    <input type="hidden" name="seq" value="${r.seq}">
                                                    <button class="btn btn-ghost btn-sm is-danger" type="submit"><ui:icon name="x" cls="icon-sm"/>移除</button>
                                                </form>
                                            </div>
                                        </td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                        <div class="form-actions">
                            <button class="btn btn-secondary" type="submit" form="scores-form">保存分值</button>
                            <span class="hint">每题 0.5–100 分，最多一位小数。加题时按题型给默认分：单选、判断 2 分，多选、填空 4 分，简答 10 分。</span>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </c:when>

        <c:otherwise>
            <div class="alert alert-info" role="status">
                <ui:icon name="info"/>
                <span>
                    下面是发布时存下的试卷快照，学生作答和判分都以它为准，之后在题库里改题不会影响这次练习。
                    <c:choose>
                        <c:when test="${p.withdrawable}">还没有学生开始作答，需要改试卷可以先撤回为草稿。</c:when>
                        <c:when test="${p.status == 'PUBLISHED'}">已有 ${p.startedCount} 名学生开始作答，不能再撤回。</c:when>
                    </c:choose>
                </span>
            </div>

            <section class="panel" id="paper" aria-labelledby="paper-title">
                <div class="panel-header">
                    <div>
                        <h2 id="paper-title">试卷</h2>
                        <p class="num">共 ${fn:length(rows)} 题，总分 ${p.totalScoreText} 分</p>
                    </div>
                </div>
                <ol class="paper">
                    <c:forEach var="r" items="${rows}">
                        <c:set var="q" value="${r.content}"/>
                        <li class="question" id="pq-${r.seq}">
                            <div class="question-meta">
                                <span>第 <b>${r.seq}</b> 题</span>
                                <span>${q.type.label}</span>
                                <span><b>${r.scoreText}</b> 分</span>
                                <span><c:out value="${q.kpName}"/> · ${q.difficultyLabel}</span>
                            </div>
                            <div class="stem rich"><c:out value="${q.stem}"/></div>
                            <c:if test="${not empty q.options}">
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
                            <c:if test="${not empty q.analysis}">
                                <div class="hint">解析：<span class="rich"><c:out value="${q.analysis}"/></span></div>
                            </c:if>
                        </li>
                    </c:forEach>
                </ol>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
