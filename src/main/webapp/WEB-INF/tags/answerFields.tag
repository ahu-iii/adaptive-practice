<%@ tag body-content="empty" pageEncoding="UTF-8" description="一道题的作答控件（作答页、今日复习共用），回显 q.answer 里已保存的答案" %>
<%@ attribute name="q" required="true" type="com.blaise.practice.model.PaperQuestion" %>
<%@ attribute name="name" required="true" description="表单字段名，也用作输入框 id 的前缀" %>
<%@ attribute name="editable" required="true" type="java.lang.Boolean" %>
<%@ attribute name="labelledby" required="true" description="题干元素的 id，选项组用它做无障碍名称" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- ' checked'、' disabled' 自带前导空格：引用它的 JSP 开了 trim-directive-whitespaces，两个 EL 之间只有空白会被删掉 --%>
<c:choose>
    <c:when test="${q.type == 'SINGLE' || q.type == 'MULTIPLE'}">
        <div class="options" role="${q.type == 'SINGLE' ? 'radiogroup' : 'group'}" aria-labelledby="${labelledby}">
            <c:forEach var="o" items="${q.options}">
                <label class="option">
                    <input type="${q.type == 'SINGLE' ? 'radio' : 'checkbox'}" name="${name}" value="${o.key}"
                        ${q.chosenKeys.contains(o.key) ? ' checked' : ''}${editable ? '' : ' disabled'}>
                    <span class="option-letter">${o.key}.</span>
                    <span class="option-text rich"><c:out value="${o.text}"/></span>
                </label>
            </c:forEach>
        </div>
    </c:when>
    <c:when test="${q.type == 'JUDGE'}">
        <div class="options options-judge" role="radiogroup" aria-labelledby="${labelledby}">
            <label class="option">
                <input type="radio" name="${name}" value="T" ${q.chosenKeys.contains('T') ? ' checked' : ''}${editable ? '' : ' disabled'}>
                <span class="option-text">对</span>
            </label>
            <label class="option">
                <input type="radio" name="${name}" value="F" ${q.chosenKeys.contains('F') ? ' checked' : ''}${editable ? '' : ' disabled'}>
                <span class="option-text">错</span>
            </label>
        </div>
    </c:when>
    <c:when test="${q.type == 'BLANK'}">
        <div class="blank-list">
            <c:forEach var="b" items="${q.blankAnswers}" varStatus="bs">
                <div class="field">
                    <label for="${name}-${bs.index}">第 ${bs.count} 空</label>
                    <input class="input input-song" id="${name}-${bs.index}" name="${name}"
                           value="${fn:escapeXml(b)}" maxlength="200" autocomplete="off" spellcheck="false"
                        ${editable ? '' : 'disabled'}>
                </div>
            </c:forEach>
        </div>
    </c:when>
    <c:otherwise>
        <div class="field">
            <label for="${name}">你的回答</label>
            <textarea class="textarea textarea-song textarea-answer" id="${name}" name="${name}"
                      maxlength="5000" aria-describedby="${name}-count" ${editable ? '' : 'disabled'}><c:out value="${q.answer}"/></textarea>
            <p class="hint num" id="${name}-count" data-count-for="${name}">最多 5000 字</p>
        </div>
    </c:otherwise>
</c:choose>

