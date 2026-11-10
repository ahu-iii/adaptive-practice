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
            <p><c:out value="${p.course.name}"/>${p.kp.topLevel ? ' · 含下面的子知识点' : ''}</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/student/mastery?courseId=${p.course.id}"><ui:icon name="gauge"/>回到掌握度</a>
        </div>
    </header>

    <c:choose>
        <c:when test="${p.available == 0}">
            <div class="empty">
                <ui:icon name="inbox"/>
                <strong>这个知识点现在没有能练的题</strong>
                <p>专项练习只出已启用的单选、多选、判断、填空题；还在没截止的练习里的题要等练习截止后才能练。</p>
            </div>
        </c:when>
        <c:otherwise>
            <section class="panel form-narrow">
                <div class="panel-header">
                    <h2>这一轮出 ${p.size} 道题</h2>
                </div>
                <div class="form">
                    <c:if test="${p.partial}">
                        <div class="alert alert-info" role="status">
                            <ui:icon name="info"/>
                            <span>一轮本来是 ${p.fullSize} 道，这个知识点现在只有 ${p.available} 道能练，这一轮就练这 ${p.available} 道。</span>
                        </div>
                    </c:if>
                    <ul class="issue-list">
                        <li>先出你没做过的题，再出以前错过的题，最后才是做对过的题。</li>
                        <li>难度从比你现在高一级的开始：你在这个知识点答对过的最难的题是“中”，就先出“难”的。</li>
                        <li>一题一题做，提交后马上看到对错和解析。答错（包括点“不会”）的题会进错题本，从明天开始复习。</li>
                        <li>每道题的结果都算进掌握度。</li>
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
