<%@ tag body-content="scriptless" pageEncoding="UTF-8" description="登录后的页面骨架：蓝黑侧栏 + 纸面内容区" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="active" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="user" value="${sessionScope.loginUser}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${title}"/> · 自适应练习与复习系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/app.css?v=${applicationScope.assetVersion}">
    <script src="${ctx}/static/js/app.js?v=${applicationScope.assetVersion}" defer></script>
</head>
<body>
<div class="shell">
    <aside class="sidebar">
        <a class="brand" href="${ctx}/">自适应练习与复习系统</a>
        <nav class="nav" aria-label="主导航">
            <c:choose>
                <c:when test="${user.role == 'ADMIN'}">
                    <ui:navItem key="home" icon="house" label="首页" href="/admin/home" active="${active}"/>
                    <ui:navItem key="users" icon="users" label="用户管理" active="${active}"/>
                    <ui:navItem key="courses" icon="book-open" label="课程管理" active="${active}"/>
                    <ui:navItem key="ai" icon="activity" label="AI 调用统计" active="${active}"/>
                </c:when>
                <c:when test="${user.role == 'TEACHER'}">
                    <ui:navItem key="home" icon="house" label="首页" href="/teacher/home" active="${active}"/>
                    <ui:navItem key="courses" icon="book-open" label="课程与知识点" active="${active}"/>
                    <ui:navItem key="questions" icon="library-big" label="题库" active="${active}"/>
                    <ui:navItem key="ai" icon="bot" label="AI 出题审核" active="${active}"/>
                    <ui:navItem key="practices" icon="clipboard-list" label="练习管理" active="${active}"/>
                    <ui:navItem key="grading" icon="file-check" label="简答题复核" active="${active}"/>
                    <ui:navItem key="stats" icon="chart-column" label="统计与导出" active="${active}"/>
                </c:when>
                <c:otherwise>
                    <ui:navItem key="home" icon="house" label="首页" href="/student/home" active="${active}"/>
                    <ui:navItem key="courses" icon="book-open" label="我的课程" active="${active}"/>
                    <ui:navItem key="practices" icon="clipboard-list" label="练习" active="${active}"/>
                    <ui:navItem key="wrongbook" icon="notebook-pen" label="错题本" active="${active}"/>
                    <ui:navItem key="review" icon="calendar-clock" label="今日复习" active="${active}"/>
                    <ui:navItem key="mastery" icon="gauge" label="掌握度" active="${active}"/>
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
            <a href="${ctx}/logout"><ui:icon name="log-out" cls="icon-sm"/>退出登录</a>
        </div>
    </aside>
    <main class="main">
        <div class="page">
            <jsp:doBody/>
        </div>
    </main>
</div>
</body>
</html>
