<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="用户管理" active="users">
    <header class="page-header">
        <div>
            <h1>用户管理</h1>
            <p>初始密码与重置后的密码均为 ${defaultPassword}，登录后须先修改。</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-primary" href="${ctx}/admin/users/new"><ui:icon name="plus"/>新建用户</a>
        </div>
    </header>

    <section class="panel">
        <form class="filter-bar panel-toolbar" method="get" action="${ctx}/admin/users" role="search">
            <div class="field">
                <label for="f-role">角色</label>
                <select class="select" id="f-role" name="role" data-autosubmit>
                    <option value="">全部角色</option>
                    <c:forEach var="r" items="${roles}">
                        <option value="${r}" ${r == role ? 'selected' : ''}>${r.label}</option>
                    </c:forEach>
                </select>
            </div>
            <div class="field field-grow">
                <label for="f-keyword">用户名或姓名</label>
                <div class="input-group">
                    <ui:icon name="search"/>
                    <input class="input" id="f-keyword" name="keyword" maxlength="50" value="<c:out value='${keyword}'/>" placeholder="输入用户名或姓名回车搜索">
                </div>
            </div>
            <button class="btn btn-secondary" type="submit">搜索</button>
            <c:if test="${not empty role || not empty keyword}">
                <a class="btn btn-ghost" href="${ctx}/admin/users">清空条件</a>
            </c:if>
        </form>

        <c:choose>
            <c:when test="${page.total == 0}">
                <div class="empty">
                    <ui:icon name="users"/>
                    <strong>没有符合条件的用户</strong>
                    <p>请调整筛选条件。</p>
                </div>
            </c:when>
            <c:otherwise>
                <div class="table-wrap">
                    <table class="table">
                        <thead>
                        <tr>
                            <th class="col-title">姓名</th>
                            <th class="col-center">角色</th>
                            <th class="col-center">状态</th>
                            <th class="num">课程</th>
                            <th class="col-center">创建时间</th>
                            <th><span class="sr-only">操作</span></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="u" items="${page.items}">
                            <tr id="u-${u.id}">
                                <td class="col-title">
                                    <strong><c:out value="${u.realName}"/></strong>
                                    <div class="cell-sub"><c:out value="${u.username}"/>${u.id == meId ? ' · 当前账号' : ''}</div>
                                </td>
                                <td class="col-center">${u.roleLabel}</td>
                                <td class="col-center"><span class="chip chip-${u.status.chip}">${u.status.label}</span></td>
                                <td class="num">
                                    <c:choose>
                                        <c:when test="${u.role == 'TEACHER'}">任教 ${u.courseCount} 门</c:when>
                                        <c:when test="${u.role == 'STUDENT'}">选课 ${u.courseCount} 门</c:when>
                                        <c:otherwise><span class="muted">—</span></c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="col-center cell-nowrap">${u.createdAtText}</td>
                                <td>
                                    <div class="row-actions is-nowrap">
                                        <details class="pop">
                                            <summary class="btn btn-ghost btn-sm"><ui:icon name="pencil" cls="icon-sm"/>改姓名</summary>
                                            <div class="pop-body">
                                                <form class="form" method="post" action="${ctx}/admin/users/rename"><ui:csrf/>
                                                    <input type="hidden" name="id" value="${u.id}">
                                                    <input type="hidden" name="back" value="<c:out value='${query}'/>">
                                                    <div class="field">
                                                        <label for="rename-${u.id}">姓名</label>
                                                        <input class="input" id="rename-${u.id}" name="realName" maxlength="50" required value="<c:out value='${u.realName}'/>">
                                                    </div>
                                                    <div class="form-actions">
                                                        <button class="btn btn-primary btn-sm" type="submit">保存姓名</button>
                                                        <button class="btn btn-ghost btn-sm" type="button" data-pop-close>取消</button>
                                                    </div>
                                                </form>
                                            </div>
                                        </details>
                                        <form method="post" action="${ctx}/admin/users/reset"
                                              data-confirm="将“${fn:escapeXml(u.realName)}”的密码重置为 ${defaultPassword}？该用户下次登录须修改密码。"><ui:csrf/>
                                            <input type="hidden" name="id" value="${u.id}">
                                            <input type="hidden" name="back" value="<c:out value='${query}'/>">
                                            <button class="btn btn-ghost btn-sm" type="submit"><ui:icon name="undo-2" cls="icon-sm"/>重置密码</button>
                                        </form>
                                        <c:choose>
                                            <c:when test="${u.id == meId}"></c:when>
                                            <c:when test="${u.active}">
                                                <form method="post" action="${ctx}/admin/users/status"
                                                      data-confirm="停用“${fn:escapeXml(u.realName)}”？停用后无法登录，已登录的会话立即失效${u.role == 'TEACHER' && u.courseCount > 0 ? '；其任教课程不受影响，更换教师请在课程管理中操作' : ''}。">
                                                    <input type="hidden" name="id" value="${u.id}">
                                                    <ui:csrf/>
                                                    <input type="hidden" name="status" value="DISABLED">
                                                    <input type="hidden" name="back" value="<c:out value='${query}'/>">
                                                    <button class="btn btn-ghost btn-sm is-danger" type="submit"><ui:icon name="lock" cls="icon-sm"/>停用</button>
                                                </form>
                                            </c:when>
                                            <c:otherwise>
                                                <form method="post" action="${ctx}/admin/users/status"><ui:csrf/>
                                                    <input type="hidden" name="id" value="${u.id}">
                                                    <input type="hidden" name="status" value="ACTIVE">
                                                    <input type="hidden" name="back" value="<c:out value='${query}'/>">
                                                    <button class="btn btn-ghost btn-sm" type="submit"><ui:icon name="check" cls="icon-sm"/>启用</button>
                                                </form>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
                <ui:pager page="${page}" path="/admin/users" unit="个"/>
            </c:otherwise>
        </c:choose>
    </section>
</ui:app>
