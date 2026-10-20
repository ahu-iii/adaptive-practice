<%@ tag body-content="empty" pageEncoding="UTF-8" description="侧栏导航项；没有 href 的项显示为“即将开放”" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="key" required="true" %>
<%@ attribute name="icon" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="href" %>
<%@ attribute name="active" %>
<%@ attribute name="count" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose>
    <c:when test="${empty href}">
        <span class="nav-item is-disabled" aria-disabled="true">
            <ui:icon name="${icon}"/><span>${label}</span><span class="soon">即将开放</span>
        </span>
    </c:when>
    <c:otherwise>
        <a class="nav-item${key == active ? ' is-active' : ''}" href="${pageContext.request.contextPath}${href}"
           <c:if test="${key == active}">aria-current="page"</c:if>>
            <ui:icon name="${icon}"/><span>${label}</span>
            <c:if test="${not empty count}"><span class="count">${count}</span></c:if>
        </a>
    </c:otherwise>
</c:choose>
