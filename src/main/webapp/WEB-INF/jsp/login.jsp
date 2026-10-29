<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:bare title="登录">
<div class="auth">
    <section class="auth-side">
        <div class="auth-intro">
            <h1>错因驱动的自适应练习与复习系统</h1>
            <p>做错的题自动收进错题本，系统分析错因，<br>再按 1、2、4、7、15 天的间隔安排复习，直到真正掌握。</p>
        </div>
        <%-- 复习曲线：按第 1、2、4、7、15 天复习时的记忆变化，由 scripts/gen-review-curve.py 生成 --%>
        <img class="auth-curve" src="${ctx}/static/img/review-curve.svg?v=${applicationScope.assetVersion}" alt="" aria-hidden="true">
        <p class="muted">Java Web 课程设计</p>
    </section>

    <main class="auth-main">
        <form class="auth-form" method="post" action="${ctx}/login">
            <header>
                <h2>登录</h2>
                <p class="muted">账号由管理员创建。忘记密码请联系管理员重置。</p>
            </header>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <ui:icon name="circle-alert"/><span><c:out value="${error}"/></span>
                </div>
            </c:if>
            <div class="form">
                <div class="field">
                    <label for="username">用户名</label>
                    <input class="input" id="username" name="username" value="<c:out value='${username}'/>"
                           required autofocus autocomplete="username">
                </div>
                <div class="field">
                    <label for="password">密码</label>
                    <input class="input" id="password" name="password" type="password"
                           required autocomplete="current-password">
                </div>
                <button type="submit" class="btn btn-primary btn-block">登录</button>
            </div>
        </form>
    </main>
</div>
</ui:bare>
