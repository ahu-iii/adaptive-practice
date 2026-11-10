<%@ tag body-content="empty" pageEncoding="UTF-8" description="POST 表单里的 CSRF 令牌隐藏域，由 CsrfFilter 校验" %>
<input type="hidden" name="_csrf" value="${sessionScope.csrfToken}">
