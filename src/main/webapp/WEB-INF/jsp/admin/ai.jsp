<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="AI 调用统计" active="ai">
    <header class="page-header">
        <div>
            <div class="title-row">
                <h1>AI 调用统计</h1>
                <c:choose>
                    <c:when test="${not applicationScope.aiEnabled}"><span class="chip chip-off">AI 已关闭</span></c:when>
                    <c:when test="${mock}"><span class="chip chip-warn">模拟模式</span></c:when>
                    <c:otherwise><span class="chip chip-ok">已开启</span></c:otherwise>
                </c:choose>
            </div>
            <p>每次调用模型都会记一条日志（功能、模型、提示词版本、Token、耗时、成败），每日额度也按它计数。系统自动触发的调用（交卷后的简答题建议分、错因分析）不算在个人额度里。</p>
        </div>
    </header>

    <section class="panel" aria-labelledby="cfg-title">
        <div class="panel-header"><h2 id="cfg-title">当前配置</h2><p>来自环境变量，修改后重启应用生效。</p></div>
        <div class="table-wrap">
            <table class="table">
                <tbody>
                <tr><th>模型</th><td><c:out value="${model}"/></td></tr>
                <tr><th>接口地址</th><td><c:out value="${baseUrl}"/></td></tr>
                <tr><th>API Key</th><td>${mock ? '模拟模式不需要' : (keySet ? '已配置' : '未配置')}</td></tr>
                <tr><th>每日额度</th><td>学生 ${quotaStudent} 次，教师 ${quotaTeacher} 次</td></tr>
                <tr><th>错题自动分析错因</th><td>${autoAnalyze ? '开启' : '关闭（学生点“分析错因”时才调用）'}</td></tr>
                </tbody>
            </table>
        </div>
    </section>

    <c:forEach var="block" items="${['today', 'week']}">
        <c:set var="rows" value="${block == 'today' ? today : week}"/>
        <section class="panel" aria-labelledby="t-${block}">
            <div class="panel-header"><h2 id="t-${block}">${block == 'today' ? '今天' : '最近 7 天'}</h2></div>
            <c:choose>
                <c:when test="${empty rows}"><p class="hint">没有调用记录。</p></c:when>
                <c:otherwise>
                    <div class="table-wrap">
                        <table class="table">
                            <thead>
                            <tr>
                                <th class="col-title">功能</th>
                                <th class="num">调用</th>
                                <th class="num">成功</th>
                                <th class="num">失败</th>
                                <th class="num">输入 Token</th>
                                <th class="num">输出 Token</th>
                                <th class="num">平均耗时</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="r" items="${rows}">
                                <tr>
                                    <td class="col-title">${r.label}</td>
                                    <td class="num">${r.calls}</td>
                                    <td class="num">${r.ok}</td>
                                    <td class="num">${r.failed}</td>
                                    <td class="num">${r.inputTokens}</td>
                                    <td class="num">${r.outputTokens}</td>
                                    <td class="num">${r.avgLatencyMs} ms</td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </c:forEach>

    <section class="panel" aria-labelledby="users-title">
        <div class="panel-header"><h2 id="users-title">今天用得最多的用户</h2></div>
        <c:choose>
            <c:when test="${empty topUsers}"><p class="hint">今天还没有用户主动调用 AI。</p></c:when>
            <c:otherwise>
                <div class="table-wrap">
                    <table class="table">
                        <thead><tr><th class="col-title">用户</th><th class="col-center">角色</th><th class="num">调用次数</th></tr></thead>
                        <tbody>
                        <c:forEach var="u" items="${topUsers}">
                            <tr>
                                <td class="col-title"><c:out value="${u.realName}"/> <span class="muted"><c:out value="${u.username}"/></span></td>
                                <td class="col-center">${u.roleLabel}</td>
                                <td class="num">${u.calls}</td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

    <section class="panel" aria-labelledby="fail-title">
        <div class="panel-header"><h2 id="fail-title">最近的失败</h2><p>调提示词、排查接口问题时看这里；“输出不合格”表示模型回复了，但内容没通过校验。</p></div>
        <c:choose>
            <c:when test="${empty failures}"><p class="hint">没有失败记录。</p></c:when>
            <c:otherwise>
                <div class="table-wrap">
                    <table class="table">
                        <thead><tr><th class="col-center">时间</th><th>功能</th><th>提示词</th><th class="col-title">原因</th></tr></thead>
                        <tbody>
                        <c:forEach var="f" items="${failures}">
                            <tr>
                                <td class="col-center cell-nowrap">${f.createdAtText}</td>
                                <td class="cell-nowrap">${f.label}</td>
                                <td class="cell-nowrap"><c:out value="${f.promptVersion}"/></td>
                                <td class="col-title"><c:out value="${f.errorMsg}"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</ui:app>
