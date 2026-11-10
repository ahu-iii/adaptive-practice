<%@ tag body-content="empty" pageEncoding="UTF-8" description="知识点一行的操作按钮：上移、下移、改名、删除" %>
<%@ attribute name="kp" required="true" type="com.blaise.practice.model.KnowledgePoint" %>
<%@ attribute name="first" type="java.lang.Boolean" description="是同级第一个时禁用“上移”" %>
<%@ attribute name="last" type="java.lang.Boolean" description="是同级最后一个时禁用“下移”" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<form method="post" action="${ctx}/teacher/knowledge-points/move"><ui:csrf/>
    <input type="hidden" name="id" value="${kp.id}">
    <button class="btn btn-ghost btn-sm btn-icon" type="submit" name="dir" value="up" ${first ? 'disabled' : ''}
            aria-label="上移“${fn:escapeXml(kp.name)}”" title="上移"><ui:icon name="arrow-up" cls="icon-sm"/></button>
    <button class="btn btn-ghost btn-sm btn-icon" type="submit" name="dir" value="down" ${last ? 'disabled' : ''}
            aria-label="下移“${fn:escapeXml(kp.name)}”" title="下移"><ui:icon name="arrow-down" cls="icon-sm"/></button>
</form>
<details class="pop">
    <summary class="btn btn-ghost btn-sm"><ui:icon name="pencil" cls="icon-sm"/>改名</summary>
    <div class="pop-body">
        <form class="form" method="post" action="${ctx}/teacher/knowledge-points/rename"><ui:csrf/>
            <input type="hidden" name="id" value="${kp.id}">
            <div class="field">
                <label for="rename-${kp.id}">新名称</label>
                <input class="input" id="rename-${kp.id}" name="name" maxlength="100" required value="<c:out value='${kp.name}'/>">
            </div>
            <div class="form-actions">
                <button class="btn btn-primary btn-sm" type="submit">保存名称</button>
                <button class="btn btn-ghost btn-sm" type="button" data-pop-close>取消</button>
            </div>
        </form>
    </div>
</details>
<form method="post" action="${ctx}/teacher/knowledge-points/delete" data-confirm="确定删除知识点“${fn:escapeXml(kp.name)}”吗？"><ui:csrf/>
    <input type="hidden" name="id" value="${kp.id}">
    <button class="btn btn-ghost btn-sm is-danger" type="submit"><ui:icon name="trash-2" cls="icon-sm"/>删除</button>
</form>
