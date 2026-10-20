<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:bare title="登录">
<div class="auth">
    <section class="auth-side">
        <div>
            <h1>错因驱动的自适应练习与复习系统</h1>
            <p>做错的题自动收进错题本，系统分析错因，再按 1、2、4、7、15 天的间隔安排复习，直到真正掌握。</p>
        </div>
        <figure class="auth-sample" aria-label="批改示例">
            <p class="stem">Servlet 的 init() 方法默认在什么时候被调用？</p>
            <ol class="options">
                <li class="option">
                    <span class="option-letter">A.
                        <svg class="pen-circle" aria-hidden="true"><use href="${ctx}/static/icons/sprite.svg?v=${applicationScope.assetVersion}#pen-circle"/></svg>
                    </span>
                    <span class="option-text">每次请求到来时</span>
                    <svg class="pen-mark" role="img" aria-label="答错"><use href="${ctx}/static/icons/sprite.svg?v=${applicationScope.assetVersion}#pen-cross"/></svg>
                </li>
                <li class="option">
                    <span class="option-letter">B.</span>
                    <span class="option-text">第一次被请求时</span>
                    <svg class="pen-mark" role="img" aria-label="正确答案"><use href="${ctx}/static/icons/sprite.svg?v=${applicationScope.assetVersion}#pen-check"/></svg>
                </li>
            </ol>
            <span class="remark">概念不清</span>
        </figure>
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
