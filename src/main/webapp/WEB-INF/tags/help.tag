<%@ tag body-content="scriptless" pageEncoding="UTF-8" description="标题旁的问号：点开看规则或统计口径，平时不占页面" %>
<%@ attribute name="label" required="true" description="读屏和悬停提示用，例如：掌握度怎么算" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<details class="pop pop-help">
    <summary class="btn btn-ghost btn-sm btn-icon" aria-label="${label}" title="${label}"><ui:icon name="circle-help" cls="icon-sm"/></summary>
    <div class="pop-body"><jsp:doBody/></div>
</details>
