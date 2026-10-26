<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="随机抽题" active="practices" script="practice">
    <header class="page-header">
        <div>
            <h1>随机抽题</h1>
            <p>给“<c:out value="${p.title}"/>”按知识点、题型和难度配额抽题。只抽已启用、还不在试卷里的题，抽到的题排在试卷最后。</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-secondary" href="${ctx}/teacher/practices/edit?id=${p.id}#paper"><ui:icon name="chevron-left"/>回到试卷</a>
        </div>
    </header>

    <c:if test="${not empty errors}">
        <div class="alert alert-error" role="alert">
            <ui:icon name="circle-alert"/>
            <div>
                <c:choose>
                    <c:when test="${empty errorIntro}"><c:out value="${errors[0]}"/></c:when>
                    <c:otherwise>
                        <p><c:out value="${errorIntro}"/></p>
                        <ul class="issue-list">
                            <c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </c:if>

    <div class="grid-2 grid-random">
        <section class="panel" aria-labelledby="rules-title">
            <div class="panel-header">
                <div>
                    <h2 id="rules-title">抽题规则</h2>
                    <p>一条规则一行。选一级知识点时，它下面的子知识点也算在内。</p>
                </div>
            </div>
            <form class="form" method="post" action="${ctx}/teacher/practices/random" novalidate>
                <input type="hidden" name="id" value="${p.id}">
                <div class="quota-list" data-quota-list>
                    <c:forEach var="qt" items="${quotas}" varStatus="st">
                        <fieldset class="quota fieldset">
                            <legend class="sr-only">第 ${st.count} 条规则</legend>
                            <div class="field">
                                <label for="kp-${st.index}">知识点</label>
                                <select class="select" id="kp-${st.index}" name="kpId">
                                    <option value="">请选择</option>
                                    <c:forEach var="kp" items="${kps}">
                                        <option value="${kp.id}" ${kp.id == qt.kpId ? 'selected' : ''}>${kp.topLevel ? '' : '　'}<c:out value="${kp.name}"/></option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="field">
                                <label for="type-${st.index}">题型</label>
                                <select class="select" id="type-${st.index}" name="type">
                                    <option value="">不限</option>
                                    <c:forEach var="t" items="${types}">
                                        <option value="${t}" ${t == qt.type ? 'selected' : ''}>${t.label}</option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="field">
                                <label for="diff-${st.index}">难度</label>
                                <select class="select" id="diff-${st.index}" name="difficulty">
                                    <option value="">不限</option>
                                    <option value="1" ${qt.difficulty == 1 ? 'selected' : ''}>易</option>
                                    <option value="2" ${qt.difficulty == 2 ? 'selected' : ''}>中</option>
                                    <option value="3" ${qt.difficulty == 3 ? 'selected' : ''}>难</option>
                                </select>
                            </div>
                            <div class="field field-count">
                                <label for="count-${st.index}">数量</label>
                                <input class="input num" id="count-${st.index}" name="count" inputmode="numeric" maxlength="3"
                                       value="${qt.count > 0 ? qt.count : ''}">
                            </div>
                            <button class="btn btn-ghost btn-sm quota-remove" type="button" data-quota-remove aria-label="删除这条规则" title="删除这条规则"><ui:icon name="x" cls="icon-sm"/></button>
                        </fieldset>
                    </c:forEach>
                </div>
                <div class="form-actions">
                    <button class="btn btn-ghost" type="button" data-quota-add><ui:icon name="plus"/>再加一条规则</button>
                </div>
                <div class="form-actions">
                    <button class="btn btn-primary" type="submit"><ui:icon name="shuffle"/>抽题并加入试卷</button>
                    <span class="hint">任何一条规则题量不够，就一道都不加，并告诉你缺几道。</span>
                </div>
            </form>
        </section>

        <section class="panel" aria-labelledby="avail-title">
            <div class="panel-header">
                <div>
                    <h2 id="avail-title">可抽的题</h2>
                    <p>已启用、还不在试卷里的题数。</p>
                </div>
            </div>
            <c:choose>
                <c:when test="${empty availability}">
                    <div class="empty">
                        <ui:icon name="library-big"/>
                        <strong>这门课还没有知识点</strong>
                        <p>先在“课程与知识点”里建知识点，再往题库里加题。</p>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="table-wrap">
                        <table class="table table-compact">
                            <thead><tr><th>知识点</th><th class="num">易</th><th class="num">中</th><th class="num">难</th><th class="num">合计</th></tr></thead>
                            <tbody>
                            <c:forEach var="a" items="${availability}">
                                <tr class="${a.topLevel ? 'is-group' : 'is-child'}">
                                    <td><c:out value="${a.name}"/></td>
                                    <td class="num ${a.easy == 0 ? 'muted' : ''}">${a.easy}</td>
                                    <td class="num ${a.medium == 0 ? 'muted' : ''}">${a.medium}</td>
                                    <td class="num ${a.hard == 0 ? 'muted' : ''}">${a.hard}</td>
                                    <td class="num">${a.total}</td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</ui:app>
