<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="forced" value="${sessionScope.loginUser.mustChangePassword}"/>
<ui:app title="修改密码" active="password">
    <header class="page-header">
        <div>
            <h1>修改密码</h1>
            <c:if test="${forced}"><p>当前为初始密码，修改后方可继续使用。</p></c:if>
        </div>
    </header>

    <section class="panel form-narrow">
        <form class="form" method="post" action="${ctx}/account/password"><ui:csrf/>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert"><ui:icon name="circle-alert"/><span><c:out value="${error}"/></span></div>
            </c:if>
            <%-- 给密码管理器认账号用，不提交 --%>
            <input type="text" autocomplete="username" value="<c:out value='${sessionScope.loginUser.username}'/>" hidden readonly>
            <div class="field">
                <label for="current">${forced ? '初始密码' : '当前密码'}</label>
                <input class="input" id="current" name="current" type="password" required autofocus autocomplete="current-password">
            </div>
            <div class="field-row">
                <div class="field">
                    <label for="next">新密码</label>
                    <input class="input" id="next" name="next" type="password" required minlength="${minLength}" maxlength="${maxLength}"
                           autocomplete="new-password" aria-describedby="next-hint">
                    <span class="hint" id="next-hint">${minLength}–${maxLength} 位，须同时包含字母和数字。</span>
                </div>
                <div class="field">
                    <label for="confirm">确认新密码</label>
                    <input class="input" id="confirm" name="confirm" type="password" required maxlength="${maxLength}"
                           autocomplete="new-password" data-match="next" aria-describedby="confirm-err">
                    <span class="field-error" id="confirm-err" hidden>两次输入的新密码不一致。</span>
                </div>
            </div>
            <div class="form-actions">
                <button class="btn btn-primary" type="submit"><ui:icon name="check" cls="icon-sm"/>保存新密码</button>
                <c:if test="${not forced}"><a class="btn btn-ghost" href="${ctx}/">取消</a></c:if>
            </div>
        </form>
    </section>
</ui:app>
