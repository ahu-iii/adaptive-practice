<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="user" value="${sessionScope.loginUser}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>首页 · 自适应练习与复习系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/app.css">
</head>
<body>
<header class="topbar">
    <strong>自适应练习与复习系统</strong>
    <span class="muted">
        <c:out value="${user.realName}"/>（<c:out value="${user.role}"/>）
        · <a href="${ctx}/logout">退出</a>
    </span>
</header>
<main class="container">
    <p class="eyebrow">
        <c:choose>
            <c:when test="${user.role == 'ADMIN'}">管理员</c:when>
            <c:when test="${user.role == 'TEACHER'}">教师</c:when>
            <c:otherwise>学生</c:otherwise>
        </c:choose>
    </p>
    <h1>你好，<c:out value="${user.realName}"/></h1>
    <p class="muted">M1 骨架已就绪。后续里程碑会把这里换成真实的功能入口。</p>
</main>
</body>
</html>
