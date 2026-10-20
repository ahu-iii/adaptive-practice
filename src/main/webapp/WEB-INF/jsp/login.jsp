<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>登录 · 自适应练习与复习系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/app.css">
</head>
<body class="center-page">
<main class="card narrow">
    <p class="eyebrow">Error-Driven Adaptive Practice</p>
    <h1>自适应练习与复习系统</h1>
    <p class="muted">错因驱动 · 间隔复习 · 知识点掌握度</p>
    <c:if test="${not empty error}">
        <p class="alert"><c:out value="${error}"/></p>
    </c:if>
    <form method="post" action="${pageContext.request.contextPath}/login" class="form">
        <label>用户名
            <input name="username" value="<c:out value='${username}'/>" required autofocus autocomplete="username">
        </label>
        <label>密码
            <input name="password" type="password" required autocomplete="current-password">
        </label>
        <button type="submit" class="btn btn-primary">登录</button>
    </form>
</main>
</body>
</html>
