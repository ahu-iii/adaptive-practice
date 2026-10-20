<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>登录 · AI 错题本</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/app.css">
</head>
<body class="center-page">
<main class="card narrow">
    <p class="eyebrow">AI Wrong-Answer Notebook</p>
    <h1>AI 智能错题本</h1>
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
