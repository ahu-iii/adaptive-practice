<%@ tag body-content="empty" pageEncoding="UTF-8" description="判分后的选项：标出学生的选择；revealed 时用红笔圈出选错的、打叉，正确选项打勾（成绩页、复习结果共用）" %>
<%@ attribute name="type" required="true" type="com.blaise.practice.model.QuestionType" %>
<%@ attribute name="options" type="java.util.List" description="选择题的选项；判断题不用传" %>
<%@ attribute name="chosen" required="true" type="java.util.Set" description="学生选了的选项（判断题是 T / F）" %>
<%@ attribute name="keys" required="true" type="java.util.Set" description="正确选项；还不能公布答案时传空集合" %>
<%@ attribute name="revealed" required="true" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="sprite" value="${pageContext.request.contextPath}/static/icons/sprite.svg?v=${applicationScope.assetVersion}"/>
<ul class="options">
    <c:forEach var="o" items="${type == 'JUDGE' ? ['T', 'F'] : options}">
        <c:set var="key" value="${type == 'JUDGE' ? o : o.key}"/>
        <c:set var="isChosen" value="${chosen.contains(key)}"/>
        <c:set var="isRight" value="${keys.contains(key)}"/>
        <li class="option${isChosen ? ' is-chosen' : ''}">
            <c:choose>
                <c:when test="${type == 'JUDGE'}">
                    <span class="option-text">${key == 'T' ? '对' : '错'}</span>
                </c:when>
                <c:otherwise>
                    <span class="option-letter">${key}.<c:if test="${revealed && isChosen && !isRight}"><svg class="pen-circle" aria-hidden="true"><use href="${sprite}#pen-circle"/></svg></c:if></span>
                    <span class="option-text rich"><c:out value="${o.text}"/></span>
                </c:otherwise>
            </c:choose>
            <c:if test="${isChosen}"><span class="option-tag">我的选择</span></c:if>
            <c:if test="${revealed && isChosen && !isRight}"><svg class="pen-mark" role="img" aria-label="选错"><use href="${sprite}#pen-cross"/></svg></c:if>
            <c:if test="${revealed && isRight}"><svg class="pen-mark" role="img" aria-label="正确答案"><use href="${sprite}#pen-check"/></svg></c:if>
        </li>
    </c:forEach>
</ul>
