<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<%-- 知识点掌握度：公式见 KpMastery，两个因子都按不同题目数算。没作答过的知识点也列出来，方便看出哪些还没练过 --%>
<ui:app title="掌握度" active="mastery">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1>掌握度</h1>
                <ui:help label="掌握度计算规则"><p>掌握度 = 最近一次答对的题目占比 ×（1 − 复习中的题目占比）。</p><p>每道题只取最近一次作答，练习、今日复习与专项练习均计入。错题复习至“已掌握”后，掌握度可达 100%。</p></ui:help>
            </div>
        </div>
        <c:if test="${not empty courses}">
            <div class="page-actions">
                <form class="page-filter" method="get" action="${ctx}/student/mastery">
                    <label for="f-course">课程</label>
                    <select class="select" id="f-course" name="courseId" data-autosubmit>
                        <c:forEach var="c" items="${courses}">
                            <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                        </c:forEach>
                    </select>
                    <noscript><button class="btn btn-secondary" type="submit">查看</button></noscript>
                </form>
            </div>
        </c:if>
    </header>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="gauge"/>
                <strong>尚未加入任何课程</strong>
                <p>加入课程并完成练习后，将按知识点显示掌握情况。</p>
            </div>
        </c:when>
        <c:otherwise>
            <c:choose>
                <c:when test="${empty rows}">
                    <div class="empty">
                        <ui:icon name="gauge"/>
                        <strong>该课程暂无知识点</strong>
                        <p>任课教师建立知识点后将在此统计。</p>
                    </div>
                </c:when>
                <c:otherwise>
                    <c:choose>
                        <c:when test="${total.questions == 0}">
                            <div class="alert alert-info" role="status">
                                <ui:icon name="info"/>
                                <span>暂无可统计的作答。交卷判分或完成专项练习后显示掌握度。</span>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <section class="panel mastery-summary" aria-label="整门课">
                                <div class="mastery-figure">
                                    <span class="result-score-label">整门课掌握度</span>
                                    <strong class="num">${total.percent}%</strong>
                                </div>
                                <p class="result-counts num">
                                    <span>作答 <b>${total.questions}</b> 道</span>
                                    <span>正确率 <b>${total.accuracyPercent}%</b></span>
                                    <span>复习中 <b>${total.reviewing}</b> 道</span>
                                </p>
                            </section>
                        </c:otherwise>
                    </c:choose>

                    <section class="panel">
                        <div class="table-wrap">
                            <table class="table">
                                <thead>
                                <tr>
                                    <th class="col-title">知识点</th>
                                    <th class="num">已作答题目</th>
                                    <th class="num">最近答对率</th>
                                    <th class="num">复习中错题</th>
                                    <th>掌握度</th>
                                    <th class="col-center">状态</th>
                                    <th><span class="sr-only">专项练习</span></th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="m" items="${rows}">
                                    <tr class="${m.kp.topLevel ? 'is-group' : 'is-child'}">
                                        <td class="col-title"><c:out value="${m.kp.name}"/></td>
                                        <c:choose>
                                            <c:when test="${m.questions == 0}">
                                                <td class="num muted">0</td>
                                                <td class="num muted">—</td>
                                                <td class="num muted">${m.reviewing}</td>
                                                <td class="muted">未作答</td>
                                                <td class="col-center"></td>
                                            </c:when>
                                            <c:otherwise>
                                                <td class="num">${m.questions}</td>
                                                <td class="num">${m.accuracyPercent}%</td>
                                                <td class="num">${m.reviewing}</td>
                                                <td>
                                                    <span class="meter" role="img" aria-label="掌握度 ${m.percent}%">
                                                        <span class="meter-track"><span class="meter-bar" style="width: ${m.percent}%"></span></span>
                                                        <span class="num">${m.percent}%</span>
                                                    </span>
                                                </td>
                                                <td class="col-center"><span class="chip chip-${m.levelChip}">${m.levelLabel}</span></td>
                                            </c:otherwise>
                                        </c:choose>
                                        <td>
                                            <%-- 薄弱的知识点按钮更醒目；没有能练的题（都在没截止的练习里，或者只有简答题）就不显示 --%>
                                            <c:if test="${drillable[m.kp.id] > 0}">
                                                <div class="row-actions">
                                                    <a class="btn ${m.weak ? 'btn-secondary' : 'btn-ghost'} btn-sm cell-nowrap"
                                                       href="${ctx}/student/drill/new?courseId=${courseId}&amp;kpId=${m.kp.id}"
                                                       title="该知识点共有 ${drillable[m.kp.id]} 道可练习题目"><ui:icon name="shuffle" cls="icon-sm"/>专项练习</a>
                                                </div>
                                            </c:if>
                                        </td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                        <p class="hint">一级知识点为其子知识点的汇总。</p>
                    </section>
                </c:otherwise>
            </c:choose>
        </c:otherwise>
    </c:choose>
</ui:app>
