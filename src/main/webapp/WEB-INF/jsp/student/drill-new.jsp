<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="p" value="${preview}"/>
<%-- 专项练习开始前的说明：抽题规则见 DrillPicker，能练的题不够一整轮时在这里先说清楚 --%>
<ui:app title="专项练习" active="mastery">
    <header class="page-header">
        <div>
            <h1>专项练习：<c:out value="${p.kp.name}"/></h1>
            <p><c:out value="${p.course.name}"/>${p.kp.topLevel ? ' · 含子知识点' : ''}</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/mastery?courseId=${p.course.id}"><ui:icon name="gauge"/>掌握度</a>
        </div>
    </header>

    <c:choose>
        <c:when test="${p.available == 0}">
            <div class="empty">
                <ui:icon name="inbox"/>
                <strong>该知识点暂无可练习的题目</strong>
                <p>专项练习仅抽取已启用的客观题；未截止练习中的题目须待截止后才可练习。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel form-narrow">
                <div class="panel-header">
                    <h2>本轮 ${p.size} 道题</h2>
                </div>
                <div class="form">
                    <c:if test="${p.partial}">
                        <div class="alert alert-info" role="status">
                            <ui:icon name="info"/>
                            <span>该知识点目前仅有 ${p.available} 道可练习的题目（每轮 ${p.fullSize} 道）。</span>
                        </div>
                    </c:if>
                    <ul class="issue-list">
                        <li>优先抽取未作答题目，其次为曾答错题目，最后为已答对题目。</li>
                        <li>初始难度高于当前掌握水平一级。</li>
                        <li>逐题提交，即时显示对错与解析；答错或跳过的题目进入错题本，次日开始复习。</li>
                        <li>每题结果计入掌握度。</li>
                    </ul>
                    <form class="form-actions" method="post" action="${ctx}/student/drill/start"><ui:csrf/>
                        <input type="hidden" name="courseId" value="${p.course.id}">
                        <input type="hidden" name="kpId" value="${p.kp.id}">
                        <button class="btn btn-primary" type="submit"><ui:icon name="arrow-right" cls="icon-sm"/>开始练习</button>
                        <a class="btn btn-ghost" href="${ctx}/student/mastery?courseId=${p.course.id}">取消</a>
                    </form>
                </div>
            </section>
        </c:otherwise>
    </c:choose>
</ui:app>
