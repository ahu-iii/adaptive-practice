<%@ page contentType="text/html;charset=UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="status" value="${not empty errorStatus ? errorStatus : requestScope['jakarta.servlet.error.status_code']}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>出错了 · 自适应练习与复习系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/app.css">
</head>
<body class="center-page">
<main class="card narrow">
    <p class="eyebrow">错误 <c:out value="${status}"/></p>
    <h1>
        <c:choose>
            <c:when test="${not empty errorMessage}"><c:out value="${errorMessage}"/></c:when>
            <c:when test="${status == 404}">页面不存在</c:when>
            <c:when test="${status == 403}">无权访问</c:when>
            <c:otherwise>服务器开小差了</c:otherwise>
        </c:choose>
    </h1>
    <p><a class="btn btn-secondary" href="${pageContext.request.contextPath}/">返回首页</a></p>
</main>
</body>
</html>
