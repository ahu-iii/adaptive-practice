<%@ tag body-content="empty" pageEncoding="UTF-8" description="Lucide 图标（static/icons/sprite.svg）" %>
<%@ attribute name="name" required="true" %>
<%@ attribute name="cls" %>
<svg class="icon ${cls}" aria-hidden="true" focusable="false"><use href="${pageContext.request.contextPath}/static/icons/sprite.svg?v=${applicationScope.assetVersion}#${name}"/></svg>
