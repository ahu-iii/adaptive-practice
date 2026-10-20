<%@ page contentType="text/html;charset=UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="status" value="${not empty errorStatus ? errorStatus : requestScope['jakarta.servlet.error.status_code']}"/>
<ui:bare title="出错了">
<main class="error-page">
    <div class="error-card">
        <span class="error-code">
            <c:out value="${status}"/>
            <svg viewBox="0 0 46 36" preserveAspectRatio="none" aria-hidden="true">
                <path d="M30 6 C18 3 5 9 4 18 C3 27 16 32 28 30 C39 28 44 20 41 12 C39 7 33 5 25 6"/>
            </svg>
        </span>
        <h1>
            <c:choose>
                <c:when test="${not empty errorMessage}"><c:out value="${errorMessage}"/></c:when>
                <c:when test="${status == 404}">页面不存在</c:when>
                <c:when test="${status == 403}">无权访问这个页面</c:when>
                <c:otherwise>服务器出了点问题</c:otherwise>
            </c:choose>
        </h1>
        <p class="muted">
            <c:choose>
                <c:when test="${status == 404}">地址可能输错了，或者页面已被删除。</c:when>
                <c:when test="${status == 403}">当前账号没有这个页面的权限。如果需要，请联系管理员。</c:when>
                <c:when test="${status >= 500}">请稍后再试。如果一直出现，请把出错的时间告诉管理员。</c:when>
                <c:otherwise>请返回上一步检查后再试。</c:otherwise>
            </c:choose>
        </p>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/"><ui:icon name="house"/>返回首页</a>
    </div>
</main>
</ui:bare>
