<%@ tag body-content="scriptless" pageEncoding="UTF-8" description="登录后的页面骨架：蓝黑侧栏 + 纸面内容区" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="active" %>
<%@ attribute name="script" description="页面专用脚本，static/js/{script}.js" %>
<%@ attribute name="refresh" description="每隔几秒自动刷新（等后台任务时用），不传不刷新" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="user" value="${sessionScope.loginUser}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <%-- app.js 的 api() 把它放进 X-CSRF-Token 请求头 --%>
    <meta name="csrf-token" content="${sessionScope.csrfToken}">
    <c:if test="${not empty refresh}"><meta http-equiv="refresh" content="${refresh}"></c:if>
    <title><c:out value="${title}"/> · 在线练习与错题复习系统</title>
    <link rel="icon" href="${ctx}/static/img/favicon.svg?v=${applicationScope.assetVersion}" type="image/svg+xml">
    <link rel="stylesheet" href="${ctx}/static/css/app.css?v=${applicationScope.assetVersion}">
    <script src="${ctx}/static/js/app.js?v=${applicationScope.assetVersion}" defer></script>
    <script src="${ctx}/static/js/rich-text.js?v=${applicationScope.assetVersion}" defer></script>
    <c:if test="${not empty script}">
        <script src="${ctx}/static/js/${script}.js?v=${applicationScope.assetVersion}" defer></script>
    </c:if>
</head>
<body>
<div class="shell">
    <aside class="sidebar">
        <a class="brand" href="${ctx}/">在线练习与错题复习系统</a>
        <nav class="nav" aria-label="主导航">
            <%-- 还没改初始密码时哪里都去不了（AuthFilter），菜单先不显示 --%>
            <c:choose>
                <c:when test="${user.mustChangePassword}"></c:when>
                <c:when test="${user.role == 'ADMIN'}">
                    <ui:navItem key="home" icon="house" label="首页" href="/admin/home" active="${active}"/>
                    <ui:navItem key="users" icon="users" label="用户管理" href="/admin/users" active="${active}"/>
                    <ui:navItem key="courses" icon="book-open" label="课程管理" href="/admin/courses" active="${active}"/>
                    <ui:navItem key="ai" icon="activity" label="AI 调用统计" href="/admin/ai" active="${active}"/>
                </c:when>
                <c:when test="${user.role == 'TEACHER'}">
                    <ui:navItem key="home" icon="house" label="首页" href="/teacher/home" active="${active}"/>
                    <ui:navItem key="courses" icon="book-open" label="课程与知识点" href="/teacher/courses" active="${active}"/>
                    <ui:navItem key="questions" icon="library-big" label="题库" href="/teacher/questions" active="${active}"/>
                    <c:if test="${applicationScope.aiEnabled}">
                        <ui:navItem key="ai" icon="bot" label="AI 出题审核" href="/teacher/ai" active="${active}"/>
                    </c:if>
                    <ui:navItem key="practices" icon="clipboard-list" label="练习管理" href="/teacher/practices" active="${active}"/>
                    <ui:navItem key="grading" icon="file-check" label="简答题复核" href="/teacher/grading" active="${active}"/>
                    <ui:navItem key="stats" icon="chart-column" label="统计与导出" href="/teacher/stats" active="${active}"/>
                </c:when>
                <c:otherwise>
                    <ui:navItem key="home" icon="house" label="首页" href="/student/home" active="${active}"/>
                    <ui:navItem key="courses" icon="book-open" label="我的课程" href="/student/courses" active="${active}"/>
                    <ui:navItem key="practices" icon="clipboard-list" label="练习" href="/student/practices" active="${active}"/>
                    <ui:navItem key="wrongbook" icon="notebook-pen" label="错题本" href="/student/wrongbook" active="${active}"/>
                    <ui:navItem key="review" icon="calendar-clock" label="今日复习" href="/student/review" active="${active}"/>
                    <ui:navItem key="mastery" icon="gauge" label="掌握度" href="/student/mastery" active="${active}"/>
                </c:otherwise>
            </c:choose>
        </nav>
        <div class="sidebar-user">
            <strong><c:out value="${user.realName}"/></strong>
            <span>
                <c:choose>
                    <c:when test="${user.role == 'ADMIN'}">管理员</c:when>
                    <c:when test="${user.role == 'TEACHER'}">教师</c:when>
                    <c:otherwise>学生</c:otherwise>
                </c:choose>
                · <c:out value="${user.username}"/>
            </span>
            <c:if test="${not user.mustChangePassword}">
                <a href="${ctx}/account/password" ${active == 'password' ? 'aria-current="page"' : ''}><ui:icon name="lock" cls="icon-sm"/>修改密码</a>
            </c:if>
            <%-- 退出是写操作：POST + CSRF 令牌，不能是一个链接 --%>
            <form method="post" action="${ctx}/logout"><ui:csrf/>
                <button type="submit"><ui:icon name="log-out" cls="icon-sm"/>退出登录</button>
            </form>
        </div>
    </aside>
    <main class="main">
        <div class="page">
            <%-- 重定向前留下的一次性提示（WebUtil.flash），显示后立即移除 --%>
            <c:if test="${not empty sessionScope.flash}">
                <c:set var="flash" value="${sessionScope.flash}"/>
                <div class="alert alert-${flash.type}" role="${flash.type == 'error' ? 'alert' : 'status'}">
                    <ui:icon name="${flash.type == 'error' ? 'circle-alert' : flash.type == 'success' ? 'circle-check' : 'info'}"/>
                    <span class="alert-msg"><c:out value="${flash.message}"/></span>
                    <button class="alert-close" type="button" data-dismiss-alert aria-label="关闭提示"><ui:icon name="x" cls="icon-sm"/></button>
                </div>
                <c:remove var="flash" scope="session"/>
            </c:if>
            <jsp:doBody/>
        </div>
    </main>
</div>
</body>
</html>
