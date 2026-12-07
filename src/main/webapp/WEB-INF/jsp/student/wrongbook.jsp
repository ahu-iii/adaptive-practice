<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="sprite" value="${ctx}/static/icons/sprite.svg?v=${applicationScope.assetVersion}"/>
<%-- 错题本：locked 的题（还在没截止的练习里）答案和解析已在 WrongBookService 里清掉，这里只显示提示 --%>
<ui:app title="错题本" active="wrongbook">
    <header class="page-header">
        <div>
            <h1>错题本</h1>
        </div>
        <div class="page-actions">
            <a class="btn btn-primary" href="${ctx}/student/review"><ui:icon name="calendar-clock"/>今日复习</a>
        </div>
    </header>

    <section class="panel" aria-label="错题">
        <form class="filter-bar panel-toolbar" method="get" action="${ctx}/student/wrongbook" role="search">
            <div class="field">
                <label for="f-course">课程</label>
                <select class="select" id="f-course" name="courseId" data-autosubmit data-clear="kpId">
                    <option value="">全部课程</option>
                    <c:forEach var="c" items="${courses}">
                        <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="field">
                <label for="f-kp">知识点</label>
                <select class="select" id="f-kp" name="kpId" data-autosubmit ${empty courseId ? 'disabled title="请先选择课程"' : ''}>
                    <option value="">${empty courseId ? '请先选择课程' : '全部知识点'}</option>
                    <c:forEach var="kp" items="${kps}">
                        <option value="${kp.id}" ${kp.id == kpId ? 'selected' : ''}>${kp.topLevel ? '' : '　'}<c:out value="${kp.name}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="field">
                <label for="f-status">状态</label>
                <select class="select" id="f-status" name="status" data-autosubmit>
                    <option value="">全部</option>
                    <c:forEach var="st" items="${statuses}">
                        <option value="${st}" ${st == status ? 'selected' : ''}>${st.label}</option>
                    </c:forEach>
                </select>
            </div>
            <c:if test="${applicationScope.aiEnabled || not empty errorType}">
                <div class="field">
                    <label for="f-error">错因</label>
                    <select class="select" id="f-error" name="errorType" data-autosubmit>
                        <option value="">全部</option>
                        <c:forEach var="et" items="${errorTypes}">
                            <option value="${et}" ${et == errorType ? 'selected' : ''}>${et.label}</option>
                        </c:forEach>
                    </select>
                </div>
            </c:if>
            <noscript><button class="btn btn-secondary" type="submit">筛选</button></noscript>
            <c:if test="${not empty courseId || not empty kpId || not empty status || not empty errorType}">
                <a class="btn btn-ghost" href="${ctx}/student/wrongbook">清空条件</a>
            </c:if>
        </form>

        <c:choose>
            <c:when test="${page.total == 0}">
                <div class="empty">
                    <ui:icon name="notebook-pen"/>
                    <c:choose>
                        <c:when test="${empty courseId && empty kpId && empty status && empty errorType}">
                            <strong>暂无错题</strong>
                            <p>交卷后答错、少选或未作答的客观题将自动收录。</p>
                        </c:when>
                        <c:otherwise>
                            <strong>没有符合条件的错题</strong>
                            <p>请调整筛选条件。</p>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:when>
            <c:otherwise>
                <ol class="paper">
                    <c:forEach var="w" items="${page.items}">
                        <c:set var="q" value="${w.question}"/>
                        <li class="question" id="w-${w.id}">
                            <div class="question-meta">
                                <span class="q-type">${q.type.label}</span>
                                <span class="q-path"><c:out value="${w.courseName}"/><span class="sep">/</span><c:out value="${q.kpName}"/></span>
                                <span class="q-facts">
                                    <span>错 <b>${w.wrongCount}</b> 次</span>
                                    <c:choose>
                                        <c:when test="${w.reviewing}"><span>下次复习 <b>${w.nextReviewText}</b></span></c:when>
                                        <c:otherwise><span>最近做错 <b>${w.lastWrongText}</b></span></c:otherwise>
                                    </c:choose>
                                    <span class="chip chip-${w.status.chip}">${w.status.label}</span>
                                </span>
                            </div>
                            <div class="stem rich"><c:out value="${q.stem}"/></div>
                            <c:set var="mine" value="${w.lastAnswer}"/>
                            <c:choose>
                                <%-- 有作答记录的选择 / 判断题：在选项上标出当时的选择；练习没截止时只标选择、不画对错 --%>
                                <c:when test="${not empty mine && (q.type.choice || q.type == 'JUDGE')}">
                                    <ui:markedOptions type="${q.type}" options="${q.options}" chosen="${mine.chosenKeys}" keys="${w.keyKeys}" revealed="${not w.locked}"/>
                                </c:when>
                                <c:when test="${not empty q.options && q.type.choice}">
                                    <ul class="options">
                                        <c:forEach var="o" items="${q.options}">
                                            <li class="option"><span class="option-letter">${o.key}.</span><span class="option-text rich"><c:out value="${o.text}"/></span></li>
                                        </c:forEach>
                                    </ul>
                                </c:when>
                            </c:choose>
                            <%-- 我的答案和正确答案左右对照（窄屏上下）。选择 / 判断题作答过的，选择已经批改在选项上，不再重复 --%>
                            <c:set var="compare" value="${not empty mine && (mine.blank || !(q.type.choice || q.type == 'JUDGE'))}"/>
                            <c:if test="${compare}">
                                <div class="answer-compare">
                                    <div class="answer-cell is-mine">
                                        <div class="answer-cell-head">
                                            <span>我的答案</span>
                                            <c:if test="${not w.locked}"><svg class="pen-mark" role="img" aria-label="答错"><use href="${sprite}#pen-cross"/></svg></c:if>
                                        </div>
                                        <c:choose>
                                            <c:when test="${mine.blank}"><div class="answer-cell-body is-blank">未作答</div></c:when>
                                            <c:otherwise><div class="answer-cell-body"><c:out value="${mine.text}"/></div></c:otherwise>
                                        </c:choose>
                                    </div>
                                    <c:if test="${not w.locked}">
                                        <div class="answer-cell is-key">
                                            <div class="answer-cell-head"><span>${q.type == 'SHORT' ? '参考答案' : '正确答案'}</span></div>
                                            <div class="answer-cell-body rich"><c:out value="${q.answerText}"/></div>
                                        </div>
                                    </c:if>
                                </div>
                            </c:if>
                            <c:choose>
                                <c:when test="${w.locked}">
                                    <p class="hint"><ui:icon name="lock" cls="icon-sm"/> 所在练习尚未截止，截止后显示答案与解析。</p>
                                </c:when>
                                <c:otherwise>
                                    <c:if test="${not compare}">
                                        <div class="answer-key">
                                            <span class="answer-key-label">正确答案</span>
                                            <span class="answer-key-text rich"><c:out value="${q.answerText}"/></span>
                                        </div>
                                    </c:if>
                                    <c:if test="${not empty q.analysis}"><div class="hint">解析：<span class="rich"><c:out value="${q.analysis}"/></span></div></c:if>
                                    <%-- AI 错因分析：分析结果会讲到正确答案，和答案一样只在练习截止后显示（WrongItem.redact 已在服务端清掉）；AI 关掉时整块不显示 --%>
                                    <c:choose>
                                        <c:when test="${applicationScope.aiEnabled && w.aiDone}">
                                            <div class="ai-note ai-analysis">
                                                <div class="ai-note-head"><ui:icon name="bot"/><span>AI 错因分析</span><span class="ai-note-meta">仅供参考</span></div>
                                                <span class="remark">${w.aiErrorType.label}</span>
                                                <div class="rich"><c:out value="${w.aiExplanation}"/></div>
                                                <c:if test="${not empty w.aiTip}"><p><span class="muted">复习建议：</span><c:out value="${w.aiTip}"/></p></c:if>
                                            </div>
                                        </c:when>
                                        <c:when test="${applicationScope.aiEnabled && w.aiStatus == 'PENDING'}">
                                            <div class="ai-note is-waiting" data-ai-pending>
                                                <div class="ai-note-head"><ui:icon name="bot"/><span>AI 正在分析错因…</span></div>
                                                <span>完成后自动更新，也可<a href="${ctx}/student/wrongbook?${fn:escapeXml(query)}#w-${w.id}" data-reload>手动刷新</a>。</span>
                                            </div>
                                        </c:when>
                                        <c:when test="${applicationScope.aiEnabled}">
                                            <form class="ai-note${w.aiStatus == 'FAILED' ? ' is-failed' : ' is-waiting'}" method="post" action="${ctx}/student/wrongbook/analyze"><ui:csrf/>
                                                <div class="ai-note-head">
                                                    <ui:icon name="bot"/>
                                                    <span>${w.aiStatus == 'FAILED' ? '错因分析失败' : 'AI 错因分析'}</span>
                                                </div>
                                                <input type="hidden" name="id" value="${w.id}">
                                                <input type="hidden" name="back" value="${fn:escapeXml(query)}">
                                                <div><button class="btn btn-secondary btn-sm" type="submit"><ui:icon name="bot" cls="icon-sm"/>${w.aiStatus == 'FAILED' ? '重新分析' : '分析错因'}</button></div>
                                            </form>
                                        </c:when>
                                    </c:choose>
                                </c:otherwise>
                            </c:choose>
                            <c:if test="${w.reviewing}">
                                <form class="row-actions" method="post" action="${ctx}/student/wrongbook/master"
                                      data-confirm="标记后不再安排复习；在练习中再次做错时将重新加入。"><ui:csrf/>
                                    <input type="hidden" name="id" value="${w.id}">
                                    <input type="hidden" name="back" value="${fn:escapeXml(query)}">
                                    <button class="btn btn-ghost btn-sm" type="submit"><ui:icon name="check" cls="icon-sm"/>标记为已掌握</button>
                                </form>
                            </c:if>
                        </li>
                    </c:forEach>
                </ol>
                <ui:pager page="${page}" path="/student/wrongbook" unit="道"/>
            </c:otherwise>
        </c:choose>
    </section>
</ui:app>
