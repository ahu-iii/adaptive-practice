<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<%-- 统计与导出：口径见 StatsDao（只算已交卷的答卷，正确率的分母是已判出对错的答案）、ClassMastery（全班平均只算作答过的学生） --%>
<ui:app title="统计与导出" active="stats">
    <header class="page-header">
        <div>
            <h1>统计与导出</h1>
        </div>
        <c:if test="${not empty courses}">
            <div class="page-actions">
                <form class="page-filter" method="get" action="${ctx}/teacher/stats">
                    <label for="f-course">课程</label>
                    <select class="select" id="f-course" name="courseId" data-autosubmit>
                        <c:forEach var="c" items="${courses}">
                            <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                        </c:forEach>
                    </select>
                    <noscript><button class="btn btn-secondary" type="submit">查看</button></noscript>
                </form>
                <c:if test="${not empty stats}">
                    <a class="btn btn-primary" href="${ctx}/teacher/stats/export?courseId=${courseId}"><ui:icon name="download"/>导出 Excel</a>
                </c:if>
            </div>
        </c:if>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="chart-column"/>
                <strong>尚未分配任教课程</strong>
                <p>管理员指定任课后显示统计。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel" aria-labelledby="practice-title">
                <div class="panel-header">
                    <div class="title-row">
                        <h2 id="practice-title">练习正确率</h2>
                        <ui:help label="正确率统计口径"><p>正确率只统计已判定对错的答案，未复核的简答题不计入。</p><p>平均分只统计已出分的答卷。</p></ui:help>
                    </div>
                    <p class="num">选课 ${stats.enrolled} 人</p>
                </div>
                <c:choose>
                    <c:when test="${empty stats.practices}">
                        <div class="empty">
                            <ui:icon name="clipboard-list"/>
                            <strong>暂无已发布的练习</strong>
                            <p>学生交卷后显示交卷人数、平均分与正确率。</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-title">练习</th>
                                    <th class="col-center">状态</th>
                                    <th class="num">交卷 / 选课</th>
                                    <th class="num">已出分</th>
                                    <th class="num">平均分</th>
                                    <th>答题正确率</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="p" items="${stats.practices}">
                                    <tr>
                                        <td class="col-title">
                                            <c:out value="${p.title}"/>
                                            <div class="cell-sub">截止 ${p.endAtText} · ${p.questionCount} 题，满分 ${p.fullScoreText}</div>
                                        </td>
                                        <td class="col-center"><span class="chip chip-${p.status.chip}">${p.status.label}</span></td>
                                        <td class="num">${p.submitted} / ${p.enrolled}</td>
                                        <td class="num">${p.graded}</td>
                                        <td class="num">${empty p.avgScore ? '—' : p.avgScoreText}</td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${empty p.accuracyPercent}"><span class="muted">暂无交卷</span></c:when>
                                                <c:otherwise>
                                                    <span class="meter" role="img" aria-label="正确率 ${p.accuracyPercent}%">
                                                        <span class="meter-track"><span class="meter-bar" style="width: ${p.accuracyPercent}%"></span></span>
                                                        <span class="num">${p.accuracyPercent}%</span>
                                                    </span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                        <div class="disclosure-list">
                        <c:forEach var="p" items="${stats.practices}">
                            <details class="disclosure">
                                <summary><ui:icon name="chevron-right" cls="icon-sm"/>每题正确率：<c:out value="${p.title}"/></summary>
                                <div class="table-wrap">
                                    <table class="table table-compact">
                                        <thead>
                                        <tr>
                                            <th class="col-center">题号</th>
                                            <th class="col-title">题目</th>
                                            <th class="num">分值</th>
                                            <th class="num">已判 / 答对</th>
                                            <th class="num">平均得分</th>
                                            <th>正确率</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        <c:forEach var="q" items="${p.questions}">
                                            <tr>
                                                <td class="col-center">${q.seq}</td>
                                                <td class="col-title">
                                                    <span class="stem-cell rich-inline"><c:out value="${q.question.stem}"/></span>
                                                    <div class="cell-sub">${q.question.type.label} · <c:out value="${q.question.kpName}"/> · ${q.question.difficultyLabel}</div>
                                                </td>
                                                <td class="num">${q.scoreText}</td>
                                                <td class="num">${q.judged} / ${q.correct}</td>
                                                <td class="num">${empty q.avgScore ? '—' : q.avgScoreText}</td>
                                                <td>
                                                    <c:choose>
                                                        <c:when test="${empty q.accuracyPercent}"><span class="muted">${q.question.type == 'SHORT' && p.submitted > 0 ? '待复核' : '—'}</span></c:when>
                                                        <c:otherwise>
                                                            <span class="meter" role="img" aria-label="正确率 ${q.accuracyPercent}%">
                                                                <span class="meter-track"><span class="meter-bar" style="width: ${q.accuracyPercent}%"></span></span>
                                                                <span class="num">${q.accuracyPercent}%</span>
                                                            </span>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </td>
                                            </tr>
                                        </c:forEach>
                                        </tbody>
                                    </table>
                                </div>
                            </details>
                        </c:forEach>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>

            <section class="panel" aria-labelledby="mastery-title">
                <div class="panel-header">
                    <div class="title-row">
                        <h2 id="mastery-title">知识点掌握度（全班）</h2>
                        <ui:help label="全班掌握度计算规则"><p>每名学生的掌握度与学生端“掌握度”页公式一致。</p><p>平均值只统计作答过该知识点的学生，低于 60% 视为薄弱。</p></ui:help>
                    </div>
                </div>
                <c:choose>
                    <c:when test="${stats.masteryEmpty}">
                        <div class="empty">
                            <ui:icon name="gauge"/>
                            <strong>暂无作答数据</strong>
                            <p>学生作答后按知识点汇总全班掌握情况。</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-title">知识点</th>
                                    <th class="num">已作答学生</th>
                                    <th>平均掌握度</th>
                                    <th class="col-center">状态</th>
                                    <th class="num">薄弱人数</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="m" items="${stats.mastery}">
                                    <tr class="${m.kp.topLevel ? 'is-group' : 'is-child'}">
                                        <td class="col-title"><c:out value="${m.kp.name}"/></td>
                                        <td class="num">${m.answered} / ${m.enrolled}</td>
                                        <c:choose>
                                            <c:when test="${empty m.average}">
                                                <td class="muted">未作答</td>
                                                <td class="col-center"></td>
                                                <td class="num muted">0</td>
                                            </c:when>
                                            <c:otherwise>
                                                <td>
                                                    <span class="meter" role="img" aria-label="平均掌握度 ${m.average}%">
                                                        <span class="meter-track"><span class="meter-bar" style="width: ${m.average}%"></span></span>
                                                        <span class="num">${m.average}%</span>
                                                    </span>
                                                </td>
                                                <td class="col-center"><span class="chip chip-${m.levelChip}">${m.levelLabel}</span></td>
                                                <td class="num">${m.weak}</td>
                                            </c:otherwise>
                                        </c:choose>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                        <p class="hint">一级知识点为其子知识点的汇总。</p>
                    </c:otherwise>
                </c:choose>
            </section>

            <section class="panel" aria-labelledby="wrong-title">
                <div class="panel-header">
                    <h2 id="wrong-title">高频错题</h2>
                    <p>按答错人数排序，显示前 10 道</p>
                </div>
                <c:choose>
                    <c:when test="${empty stats.wrong}">
                        <div class="empty">
                            <ui:icon name="notebook-pen"/>
                            <strong>暂无错题</strong>
                            <p>学生交卷后按答错人数排列。</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-center">排名</th>
                                    <th class="col-title">题目</th>
                                    <th class="num">答错学生数</th>
                                    <th class="num">累计错误次数</th>
                                    <th class="num">复习中人数</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="w" items="${stats.wrong}" varStatus="i">
                                    <tr>
                                        <td class="col-center">${i.count}</td>
                                        <td class="col-title">
                                            <span class="stem-cell rich-inline"><c:out value="${w.stem}"/></span>
                                            <div class="cell-sub">${w.type.label} · <c:out value="${w.kpName}"/> · ${w.difficultyLabel}</div>
                                        </td>
                                        <td class="num">${w.students}</td>
                                        <td class="num">${w.wrongTimes}</td>
                                        <td class="num">${w.reviewing}</td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
