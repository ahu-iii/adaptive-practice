<%@ tag body-content="scriptless" pageEncoding="UTF-8" description="不带侧栏的页面骨架：登录页、错误页" %>
<%@ attribute name="title" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${title}"/> · 自适应练习与复习系统</title>
    <link rel="icon" href="${pageContext.request.contextPath}/static/img/favicon.svg?v=${applicationScope.assetVersion}" type="image/svg+xml">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/app.css?v=${applicationScope.assetVersion}">
</head>
<body>
<jsp:doBody/>
</body>
</html>
