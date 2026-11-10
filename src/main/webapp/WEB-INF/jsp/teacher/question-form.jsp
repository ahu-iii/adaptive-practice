<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="isNew" value="${empty q.id}"/>
<c:set var="choice" value="${q.type == 'SINGLE' || q.type == 'MULTIPLE'}"/>
<ui:app title="${isNew ? '新建题目' : '编辑题目'}" active="questions" script="question-form">
    <header class="page-header">
        <div>
            <c:choose>
                <c:when test="${isNew}">
                    <h1>新建题目</h1>
                    <p>保存后直接启用，可以被组进练习。</p>
                </c:when>
                <c:otherwise>
                    <%-- 状态属于这道题本身，跟在标题后面；说明文字单独一行 --%>
                    <div class="title-row">
                        <h1>编辑题目</h1>
                        <span class="chip chip-${q.status.chip}">${q.status.label}</span>
                    </div>
                    <p>${q.source.label}。已发布的练习用的是发布时的快照，这里的修改不会影响已发布练习和历史成绩。</p>
                </c:otherwise>
            </c:choose>
        </div>
    </header>

    <c:if test="${empty courses}">
        <div class="empty">
            <ui:icon name="library-big"/>
            <strong>你还没有任教的课程</strong>
            <p>管理员把课程指定给你之后才能录入题目。</p>
        </div>
    </c:if>

    <c:if test="${not empty courses}">
    <section class="panel form-narrow">
        <form class="form" id="question-form" method="post" action="${ctx}/teacher/questions/save" novalidate><ui:csrf/>
            <c:if test="${not empty errors}">
                <div class="alert alert-error" role="alert">
                    <ui:icon name="circle-alert"/><span>有 ${errors.size()} 处需要修改，见下方标红的地方。</span>
                </div>
            </c:if>
            <c:if test="${not isNew}"><input type="hidden" name="id" value="${q.id}"></c:if>
            <c:if test="${not empty back}"><input type="hidden" name="back" value="<c:out value='${back}'/>"></c:if>

            <div class="field-row field-row-question">
                <div class="field">
                    <label for="courseId">课程</label>
                    <c:choose>
                        <c:when test="${isNew}">
                            <select class="select" id="courseId" name="courseId">
                                <c:forEach var="c" items="${courses}">
                                    <option value="${c.id}" ${c.id == q.courseId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                                </c:forEach>
                            </select>
                        </c:when>
                        <c:otherwise>
                            <%-- 只读：锁图标代替下方提示，四个字段保持同一高度 --%>
                            <div class="input-group" title="题目建好后不能换课程">
                                <ui:icon name="lock"/>
                                <input class="input" id="courseId" value="<c:out value='${q.courseName}'/>" readonly aria-describedby="courseId-hint">
                            </div>
                            <span class="sr-only" id="courseId-hint">题目建好后不能换课程</span>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div class="field">
                    <label for="kpId">知识点</label>
                    <select class="select" id="kpId" name="kpId" ${not empty errors.kpId ? 'aria-invalid="true" aria-describedby="kpId-err"' : ''}>
                        <option value="">请选择</option>
                        <c:forEach var="kp" items="${kps}">
                            <c:if test="${isNew || kp.courseId == q.courseId}">
                                <option value="${kp.id}" data-course="${kp.courseId}" ${kp.id == q.kpId ? 'selected' : ''}><c:out value="${kp.fullName}"/></option>
                            </c:if>
                        </c:forEach>
                    </select>
                    <c:if test="${not empty errors.kpId}"><span class="field-error" id="kpId-err"><c:out value="${errors.kpId}"/></span></c:if>
                </div>
                <div class="field">
                    <label for="type">题型</label>
                    <select class="select" id="type" name="type">
                        <c:forEach var="t" items="${types}">
                            <option value="${t}" ${t == q.type ? 'selected' : ''}>${t.label}</option>
                        </c:forEach>
                    </select>
                </div>
                <div class="field">
                    <label for="difficulty">难度</label>
                    <select class="select" id="difficulty" name="difficulty">
                        <option value="1" ${q.difficulty == 1 ? 'selected' : ''}>易</option>
                        <option value="2" ${q.difficulty == 2 ? 'selected' : ''}>中</option>
                        <option value="3" ${q.difficulty == 3 ? 'selected' : ''}>难</option>
                    </select>
                </div>
            </div>

            <div class="field">
                <label for="stem">题干</label>
                <textarea class="textarea textarea-song" id="stem" name="stem" rows="4" maxlength="2000"
                          ${not empty errors.stem ? 'aria-invalid="true" aria-describedby="stem-err"' : ''}><c:out value="${q.stem}"/></textarea>
                <c:choose>
                    <c:when test="${not empty errors.stem}"><span class="field-error" id="stem-err"><c:out value="${errors.stem}"/></span></c:when>
                    <c:otherwise><span class="hint">填空题用 ____ 表示要填的空。</span></c:otherwise>
                </c:choose>
            </div>

            <%-- 单选 / 多选：选项 + 勾选正确答案 --%>
            <fieldset class="field fieldset" data-types="SINGLE MULTIPLE" ${choice ? '' : 'hidden'}>
                <legend class="field-label">选项和正确答案</legend>
                <span class="hint" data-answer-hint>${q.type == 'MULTIPLE' ? '勾选所有正确选项（至少两个）。' : '勾选唯一的正确选项。'}</span>
                <div class="option-editor">
                    <c:forEach var="o" items="${optionRows}">
                        <div class="option-edit">
                            <label class="answer-pick" title="${o.key} 是正确答案">
                                <input type="${q.type == 'MULTIPLE' ? 'checkbox' : 'radio'}" name="answerKey" value="${o.key}"
                                       ${choice && q.answerKeys.contains(o.key) ? 'checked' : ''}>
                                <span class="sr-only">${o.key} 是正确答案</span>
                            </label>
                            <span class="option-letter">${o.key}.</span>
                            <input class="input" name="option${o.key}" maxlength="500" aria-label="选项 ${o.key}"
                                   value="<c:out value='${o.text}'/>" placeholder="${o.key == 'A' || o.key == 'B' ? '必填' : '选填'}">
                        </div>
                    </c:forEach>
                </div>
                <c:if test="${not empty errors.options}"><span class="field-error"><c:out value="${errors.options}"/></span></c:if>
                <c:if test="${choice && not empty errors.answer}"><span class="field-error"><c:out value="${errors.answer}"/></span></c:if>
            </fieldset>

            <%-- 判断 --%>
            <fieldset class="field fieldset" data-types="JUDGE" ${q.type == 'JUDGE' ? '' : 'hidden'}>
                <legend class="field-label">正确答案</legend>
                <div class="choice-group">
                    <label class="check"><input type="radio" name="answerJudge" value="T" ${q.type == 'JUDGE' && q.answer == 'T' ? 'checked' : ''}>对</label>
                    <label class="check"><input type="radio" name="answerJudge" value="F" ${q.type == 'JUDGE' && q.answer == 'F' ? 'checked' : ''}>错</label>
                </div>
                <c:if test="${q.type == 'JUDGE' && not empty errors.answer}"><span class="field-error"><c:out value="${errors.answer}"/></span></c:if>
            </fieldset>

            <%-- 填空 --%>
            <div class="field" data-types="BLANK" ${q.type == 'BLANK' ? '' : 'hidden'}>
                <label for="answerBlank">每个空的答案</label>
                <textarea class="textarea" id="answerBlank" name="answerBlank" rows="3"
                          ${q.type == 'BLANK' && not empty errors.answer ? 'aria-invalid="true"' : ''}><c:out value="${q.blankLines}"/></textarea>
                <c:choose>
                    <c:when test="${q.type == 'BLANK' && not empty errors.answer}"><span class="field-error"><c:out value="${errors.answer}"/></span></c:when>
                    <c:otherwise><span class="hint">每行对应一个空，按题干里空的顺序填写。同一个空有多种写法都算对时，用竖线隔开，例如 destroy | destroy()。判分时忽略首尾空格、全角半角和英文大小写。</span></c:otherwise>
                </c:choose>
            </div>

            <%-- 简答 --%>
            <div class="field" data-types="SHORT" ${q.type == 'SHORT' ? '' : 'hidden'}>
                <label for="answerShort">参考答案</label>
                <textarea class="textarea" id="answerShort" name="answerShort" rows="4" maxlength="2000"
                          ${q.type == 'SHORT' && not empty errors.answer ? 'aria-invalid="true"' : ''}><c:if test="${q.type == 'SHORT'}"><c:out value="${q.answer}"/></c:if></textarea>
                <c:choose>
                    <c:when test="${q.type == 'SHORT' && not empty errors.answer}"><span class="field-error"><c:out value="${errors.answer}"/></span></c:when>
                    <c:otherwise><span class="hint">简答题不自动判分，教师复核时对照参考答案给分。写成几个得分要点更方便复核。</span></c:otherwise>
                </c:choose>
            </div>

            <div class="field">
                <label for="analysis">解析</label>
                <textarea class="textarea" id="analysis" name="analysis" rows="3" maxlength="2000"
                          ${not empty errors.analysis ? 'aria-invalid="true"' : ''}><c:out value="${q.analysis}"/></textarea>
                <c:choose>
                    <c:when test="${not empty errors.analysis}"><span class="field-error"><c:out value="${errors.analysis}"/></span></c:when>
                    <c:otherwise><span class="hint">选填。练习截止后学生才能看到解析。</span></c:otherwise>
                </c:choose>
            </div>

            <div class="form-actions">
                <button class="btn btn-primary" type="submit">保存题目</button>
                <c:if test="${isNew}">
                    <button class="btn btn-secondary" type="submit" name="next" value="new">保存并录入下一题</button>
                </c:if>
                <a class="btn btn-ghost" href="${ctx}${empty back ? '/teacher/questions' : back}">取消</a>
            </div>
        </form>
    </section>
    </c:if>
</ui:app>
