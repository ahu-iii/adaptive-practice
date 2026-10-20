<%@ tag body-content="empty" pageEncoding="UTF-8" description="分页条：保留当前所有查询参数，只替换 page" %>
<%@ attribute name="page" required="true" type="com.blaise.practice.model.Page" %>
<%@ attribute name="path" required="true" description="列表地址，例如 /teacher/questions" %>
<%@ attribute name="unit" description="计数单位，默认“条”" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="u" value="${empty unit ? '条' : unit}"/>
<nav class="pager" aria-label="分页">
    <span class="num">第 ${page.from}–${page.to} ${u}，共 ${page.total} ${u}</span>
    <c:if test="${page.totalPages > 1}">
        <span class="pager-links">
            <c:url var="prevUrl" value="${path}">
                <c:forEach var="p" items="${paramValues}">
                    <c:if test="${p.key != 'page'}"><c:forEach var="v" items="${p.value}"><c:param name="${p.key}" value="${v}"/></c:forEach></c:if>
                </c:forEach>
                <c:param name="page" value="${page.page - 1}"/>
            </c:url>
            <c:url var="nextUrl" value="${path}">
                <c:forEach var="p" items="${paramValues}">
                    <c:if test="${p.key != 'page'}"><c:forEach var="v" items="${p.value}"><c:param name="${p.key}" value="${v}"/></c:forEach></c:if>
                </c:forEach>
                <c:param name="page" value="${page.page + 1}"/>
            </c:url>
            <c:choose>
                <c:when test="${page.hasPrev}"><a class="btn btn-secondary btn-sm" href="${prevUrl}" rel="prev"><ui:icon name="chevron-left" cls="icon-sm"/>上一页</a></c:when>
                <c:otherwise><span class="btn btn-secondary btn-sm" aria-disabled="true"><ui:icon name="chevron-left" cls="icon-sm"/>上一页</span></c:otherwise>
            </c:choose>
            <span class="pager-current num">${page.page} / ${page.totalPages}</span>
            <c:choose>
                <c:when test="${page.hasNext}"><a class="btn btn-secondary btn-sm" href="${nextUrl}" rel="next">下一页<ui:icon name="chevron-right" cls="icon-sm"/></a></c:when>
                <c:otherwise><span class="btn btn-secondary btn-sm" aria-disabled="true">下一页<ui:icon name="chevron-right" cls="icon-sm"/></span></c:otherwise>
            </c:choose>
        </span>
    </c:if>
</nav>
