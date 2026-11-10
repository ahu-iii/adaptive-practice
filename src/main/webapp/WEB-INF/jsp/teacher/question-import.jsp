<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<ui:app title="Excel 导入题目" active="questions">
    <header class="page-header">
        <div>
            <h1>Excel 导入题目</h1>
            <p>下载模板，按格式逐行填写，再上传导入到某门课。</p>
        </div>
        <div class="page-actions">
            <a class="btn btn-ghost" href="${ctx}/teacher/questions${empty courseId ? '' : '?courseId='.concat(courseId)}"><ui:icon name="chevron-left"/>返回题库</a>
        </div>
    </header>

    <c:if test="${not empty error}">
        <div class="alert alert-error" role="alert"><ui:icon name="circle-alert"/><span><c:out value="${error}"/></span></div>
    </c:if>

    <c:if test="${not empty result && not result.ok}">
        <section class="panel import-issues">
            <div class="alert alert-error" role="alert">
                <ui:icon name="circle-alert"/>
                <span>有 ${fn:length(result.errors)} 行不合格，整份文件都没有导入。先按下面的汇总把问题改掉，再重新上传。</span>
            </div>

            <div class="panel-header">
                <div>
                    <h2>问题汇总</h2>
                    <p>同样的问题合成一条，影响行数多的排在前面。行号是 Excel 里看到的行号。</p>
                </div>
                <c:if test="${not empty result.report}">
                    <a class="btn btn-secondary btn-sm" href="${ctx}/teacher/questions/import/report"><ui:icon name="download" cls="icon-sm"/>下载错误报告</a>
                </c:if>
            </div>
            <div class="table-wrap">
                <table class="table">
                    <thead><tr><th>问题</th><th>出现在第几行</th><th class="num">行数</th></tr></thead>
                    <tbody>
                    <c:forEach var="g" items="${result.groups}">
                        <tr>
                            <td><c:out value="${g.message}"/></td>
                            <td class="num-list">${g.rowsText}</td>
                            <td class="num">${g.count}</td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </div>
            <c:if test="${not empty result.report}">
                <p class="hint">错误报告就是你上传的文件，最后多了一列“问题”，写着每个出错行的原因。直接在这份文件里改，改好后上传它即可，“问题”这一列会被忽略。</p>
            </c:if>

            <details class="disclosure">
                <summary>
                    <ui:icon name="chevron-right" cls="icon-sm"/>
                    逐行明细
                    <span class="muted">
                        <c:choose>
                            <c:when test="${result.hiddenRows > 0}">（页面列出前 ${fn:length(result.preview)} 行，其余 ${result.hiddenRows} 行见错误报告）</c:when>
                            <c:otherwise>（共 ${fn:length(result.preview)} 行）</c:otherwise>
                        </c:choose>
                    </span>
                </summary>
                <div class="table-wrap">
                    <table class="table">
                        <thead><tr><th class="num">行号</th><th>问题</th></tr></thead>
                        <tbody>
                        <c:forEach var="e" items="${result.preview}">
                            <tr>
                                <td class="num">第 ${e.rowNum} 行</td>
                                <td>
                                    <ul class="issue-list">
                                        <c:forEach var="m" items="${e.messages}"><li><c:out value="${m}"/></li></c:forEach>
                                    </ul>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </details>
        </section>
    </c:if>

    <c:choose>
        <c:when test="${empty courses}">
            <div class="empty">
                <ui:icon name="library-big"/>
                <strong>你还没有任教的课程</strong>
                <p>管理员把课程指定给你之后才能导入题目。</p>
            </div>
        </c:when>
        <c:otherwise>
            <div class="grid-2">
                <section class="panel">
                    <div class="panel-header"><h2>上传文件</h2></div>
                    <form class="form" method="post" action="${ctx}/teacher/questions/import" enctype="multipart/form-data"><ui:csrf/>
                        <div class="field">
                            <label for="courseId">导入到课程</label>
                            <select class="select" id="courseId" name="courseId" required>
                                <c:forEach var="c" items="${courses}">
                                    <option value="${c.id}" ${c.id == courseId ? 'selected' : ''}><c:out value="${c.name}"/>（${c.kpCount} 个知识点）</option>
                                </c:forEach>
                            </select>
                            <span class="hint">“知识点”列要写这门课里已有的知识点。</span>
                        </div>
                        <div class="field">
                            <label for="file">Excel 文件</label>
                            <input class="input" id="file" type="file" name="file" required
                                   accept=".xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel">
                            <span class="hint">.xlsx 或 .xls，不超过 2 MB，一次最多 1000 道题。</span>
                        </div>
                        <div class="form-actions">
                            <button class="btn btn-primary" type="submit"><ui:icon name="upload"/>开始导入</button>
                        </div>
                    </form>
                </section>

                <section class="panel">
                    <div class="panel-header">
                        <h2>填写规则</h2>
                        <a class="btn btn-secondary btn-sm" href="${ctx}/teacher/questions/template"><ui:icon name="download" cls="icon-sm"/>下载模板</a>
                    </div>
                    <div class="table-wrap">
                        <table class="table">
                            <tbody>
                            <tr><td>题型</td><td>单选、多选、判断、填空、简答</td></tr>
                            <tr><td>知识点</td><td>写名称；有重名时写成“一级/二级”</td></tr>
                            <tr><td>难度</td><td>1、2、3 或 易、中、难，不填为中</td></tr>
                            <tr><td>选项A–F</td><td>只有单选、多选要填，从 A 开始连续填写</td></tr>
                            <tr><td>答案</td><td>单选 B；多选 A,C；判断 对/错；填空每个空用分号隔开，多种写法用竖线隔开；简答填参考答案</td></tr>
                            </tbody>
                        </table>
                    </div>
                    <p class="hint">有一行不合格就整份不导入，页面会列出每行的问题。题型和题干都与已有题目相同的行算重复题，自动跳过。</p>
                </section>
            </div>
        </c:otherwise>
    </c:choose>
</ui:app>
