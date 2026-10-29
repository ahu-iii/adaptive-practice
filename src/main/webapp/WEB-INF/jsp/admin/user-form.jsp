<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="新建用户" active="users">
    <header class="page-header">
        <div>
            <h1>新建用户</h1>
            <p>初始密码是 ${defaultPassword}。学生建好后，到“课程管理”里把学生加进选课名单；教师要在课程里被指定为任课教师才能看到课程。</p>
        </div>
    </header>

    <section class="panel form-narrow">
        <form class="form" method="post" action="${ctx}/admin/users/create">
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert"><ui:icon name="circle-alert"/><span><c:out value="${error}"/></span></div>
            </c:if>
            <fieldset class="field fieldset">
                <legend class="field-label">角色</legend>
                <div class="choice-group">
                    <c:forEach var="r" items="${roles}">
                        <label class="check">
                            <input type="radio" name="role" value="${r}" ${r == role ? 'checked' : ''} required>
                            <span>${r.label}</span>
                        </label>
                    </c:forEach>
                </div>
            </fieldset>
            <div class="field-row">
                <div class="field">
                    <label for="username">用户名</label>
                    <input class="input" id="username" name="username" maxlength="30" required pattern="[A-Za-z0-9_.\-]{3,30}"
                           autocomplete="off" aria-describedby="username-hint" value="<c:out value='${username}'/>">
                    <span class="hint" id="username-hint">登录用，3–30 位字母、数字、下划线、点或减号，建好后不能改。学生可以用学号。</span>
                </div>
                <div class="field">
                    <label for="realName">姓名</label>
                    <input class="input" id="realName" name="realName" maxlength="50" required value="<c:out value='${realName}'/>">
                </div>
            </div>
            <div class="form-actions">
                <button class="btn btn-primary" type="submit"><ui:icon name="plus" cls="icon-sm"/>创建账号</button>
                <a class="btn btn-ghost" href="${ctx}/admin/users">取消</a>
            </div>
        </form>
    </section>
</ui:app>
