<%@ tag body-content="scriptless" pageEncoding="UTF-8" description="不带侧栏的页面骨架：登录页、错误页" %>
<%@ attribute name="title" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${title}"/> · 在线练习与错题复习系统</title>
    <link rel="icon" href="${pageContext.request.contextPath}/static/img/favicon.svg?v=${applicationScope.assetVersion}" type="image/svg+xml">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/app.css?v=${applicationScope.assetVersion}">
    <script src="${pageContext.request.contextPath}/static/js/app.js?v=${applicationScope.assetVersion}" defer></script>
</head>
<body>
<jsp:doBody/>
</body>
</html>
