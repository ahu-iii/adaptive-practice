# 设计系统：红笔批改

系统的界面就像一本用蓝黑墨水写的作业本：页面是纸，导航和按钮是墨水，**只有“错”用红笔**。学生一看到红色，就知道那是老师（或系统）在批改。

- 样式：`src/main/webapp/static/css/app.css`（唯一的样式表，所有令牌和组件都在这里）
- 组件示例：`/static/styleguide.html`（启动后访问 `http://localhost:8090/adaptive-practice/static/styleguide.html`）
- 选型过程：`docs/design/style-options.html`（当时比较过的四套方案）

## 1. 颜色

| 令牌 | 值 | 用途 |
|---|---|---|
| `--navy-800` | `#1D2B4A` | 品牌色：侧栏底色、主按钮、登录页左侧 |
| `--navy-600` | `#33467A` | 主按钮悬停、链接 |
| `--navy-100` | `#DCE3F0` | 侧栏文字、选中文字底色 |
| `--paper` | `#F2F4F8` | 页面底色 |
| `--surface` | `#FFFFFF` | 面板、输入框 |
| `--line` / `--line-strong` | `#DCE1EA` / `#B7C0CF` | 分隔线 / 控件边框 |
| `--ink` / `--ink-2` / `--ink-3` | `#1B2232` / `#545D70` / `#6B7385` | 正文 / 次要文字 / 占位符 |
| `--pen` | `#D0202E` | **批改红** |
| `--ok` `--warn` `--info` | `#1F7349` `#8F5400` `#2B5592` | 正确/已启用、待处理、进行中 |

**红色只用于批改和出错。** 可以用在：批改痕迹（圈、叉，以及老师习惯用红笔打的勾）、错因批注、分数、表单校验失败、错误提示、删除等危险操作。不能用在：装饰、强调标题、普通链接、“新”标记。“已启用”“已出分”这类正常状态用绿色。

所有颜色都写成令牌，组件里不出现裸色值。文字对比度：正文 ≥ 4.5:1，`--ink-3` 只用于占位符和辅助说明。

## 2. 字体

| 用途 | 令牌 | 字体 |
|---|---|---|
| 界面、正文、表格 | `--font-sans` | 系统黑体：苹方 / 微软雅黑 |
| 题干和选项 | `--font-song` | 系统宋体：宋体-简 / 宋体（和印刷试卷一致） |
| 批注（错因、分数） | `--font-pen` | Long Cang 手写体子集（`static/fonts/longcang-pen.woff2`，12 KB） |

- 不依赖 Google Fonts 等外部字体服务，校园网和离线答辩都能正常显示。
- 手写体子集只包含错因类型、分数和少数批改用字（见 `app.css` 顶部和生成命令）。**手写体只能用在一两个词上**，不能用于句子或标题。需要新的字时重新生成子集：

  ```bash
  uvx --from 'fonttools[woff]' pyftsubset LongCang-Regular.ttf --text="概念不清审题错误计算记忆粗心…" --flavor=woff2 --output-file=src/main/webapp/static/fonts/longcang-pen.woff2
  ```

- 字号阶梯：12 / 13 / 14 / 16 / 18 / 22 / 28（`--text-xs` … `--text-3xl`）。界面基准 14px，题干 18px。
- 数字对齐的地方加 `.num`（等宽数字）。

## 3. 间距、圆角、层级

- 间距用 4 的倍数：`--sp-1`(4) `--sp-2`(8) `--sp-3`(12) `--sp-4`(16) `--sp-5`(20) `--sp-6`(24) `--sp-8`(32) `--sp-12`(48)。兄弟元素之间用 `gap`，不用逐个 margin。
- 圆角：`--r-sm` 4px、`--r-md` 6px，胶囊标签用 `--r-full`。
- 层级靠 1px 边框区分，不用阴影。只有弹出层用 `--shadow-pop`。
- 焦点：输入框和按钮获得焦点时显示 `--focus-ring`（蓝黑 18%），不使用浏览器默认蓝框。

## 3.1 动效与反馈

动效只用来交代“发生了什么”，短、轻，不做装饰；系统设置了“减少动态效果”时全部关闭。

| 令牌 | 值 | 用途 |
|---|---|---|
| `--dur-fast` | 120ms | 悬停、按下、边框和底色变化 |
| `--dur` | 180ms | 提示条、弹出层出现 |
| `--ease-out` | `cubic-bezier(.2, .7, .3, 1)` | 进入类动画的缓动 |

- 按钮按下时下沉 1px；表单提交后，被点的按钮图标换成转圈（`.is-busy`），同一个表单不会重复提交。
- 提示条和弹出层出现时从上方 4px 淡入；打开弹出层的按钮保持高亮，弹出层里有“取消”（`data-pop-close`）。
- 操作完回到列表时，地址带上 `#q-<id>` / `#kp-<id>`，刚操作的那一行用浅蓝底淡出一次（约 2.4 秒），不留常驻高亮。

## 4. 页面骨架（JSP 标签文件）

```jsp
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<ui:app title="题库" active="questions">   <%-- 登录后的页面：蓝黑侧栏 + 内容区 --%>
    <header class="page-header">…</header>
    …
</ui:app>

<ui:bare title="登录">…</ui:bare>          <%-- 不带侧栏：登录页、错误页 --%>

<ui:icon name="search"/>                   <%-- 图标，名字见 static/icons/sprite.svg --%>
```

- `<ui:app>` 的 `script` 属性加载页面专用脚本（`static/js/{script}.js`）；重定向前用 `WebUtil.flash(...)` 留下的提示由 `<ui:app>` 显示在内容区顶部。
- 侧栏菜单在 `WEB-INF/tags/app.tag` 里按角色定义。新模块上线时，给对应的 `<ui:navItem>` 加上 `href`，它就会从“即将开放”变成可点击的链接；`active` 和页面传入的值一致时高亮。
- 窄屏（≤ 900px）侧栏自动变成两行顶部横条（首行系统名与账号操作，次行主导航横向滚动），不需要额外代码。
- 表格里的题干摘要（`.rich-inline`）遇到代码块时渲染为紧凑的 `.rt-badge`（`代码` / `代码 · 语言`），避免表格行高被压成一长串代码。

## 5. 组件

| 组件 | class | 说明 |
|---|---|---|
| 页面标题 | `.page-header` + `.page-actions` | 左边标题，右边操作按钮；标题下面只放数据（课程、题数、截止时间）或一句不超过 30 字的操作提示，规则和统计口径放进 `<ui:help>`；对象有状态时用 `.title-row` 把状态标签放在标题右侧，说明另起一行 |
| 课程切换 | `.page-actions` › `form.page-filter`（`label` + `select[data-autosubmit]`） | 页面只有一个“课程”筛选时（统计、掌握度、学生的练习列表）放在标题右侧，不单独占一块面板；下拉框按课程名定宽，不截断 |
| 只读字段 | `.input-group` + `<ui:icon name="lock"/>` + `input.input[readonly]` | 浅灰底加锁图标，原因写在 `title` 和读屏用的 `aria-describedby` 里，不在下方加提示，免得和同行字段高度不齐 |
| 按钮 | `.btn` + `.btn-primary` / `-secondary` / `-ghost` / `-danger`，尺寸 `.btn-sm`、`.btn-block`；只有图标时加 `.btn-icon`（正方形，必须有 `aria-label`）；要和上方正文左对齐的 ghost 按钮加 `.btn-flush` | 每个区域最多一个主按钮；按钮文字写动作（“发布练习”，不写“确定”）；上移 / 下移统一用箭头图标按钮 |
| 表单 | `.form` › `.field` › `label` + `.input` / `.select` / `.textarea` + `.hint` / `.field-error` | 必须有可见的 label；出错时给输入框加 `aria-invalid="true"`，错误文字放在输入框下方 |
| 带图标的输入框 | `.input-group` | 搜索框 |
| 提示条 | `.alert` + `.alert-error` / `-info` / `-success`（含 `.alert-close` 关闭按钮） | 错误提示写清楚哪里错了、怎么改；Flash 提示可手动关闭 |
| 状态标签 | `.chip` + `.chip-ok` / `-warn` / `-err` / `-info` / `-off` | 对应关系见下表 |
| 面板 | `.panel` + `.panel-header` | 白底区块，不嵌套面板 |
| 表格 | `.table-wrap` › `.table`，数字列 `.num`，短属性列 `.col-center`（短词再加 `.cell-nowrap`），名称列 `.col-title`；配置项这类键值表把字段名写成 `tbody th` | 窄屏时表格在自己的容器里横向滚动；题数、状态、时间段这类短属性列表头和内容一起居中；名称列有最小宽度，不会被挤成一两个字一行；每行末尾放明确的操作按钮（“编辑”“查看”），不只靠标题链接 |
| 空状态 | `.empty` | 写明“这里会出现什么、怎么产生”，不只写“暂无数据” |
| 筛选栏 | `.filter-bar.panel-toolbar` › `.field`（`.field-grow` 占满剩余宽度） | 放在列表面板顶部，用细线和下面的表格隔开，和列表是同一块面板（不要筛选一块、列表一块）；筛选后没有结果时，空状态也在这块面板里。下拉框按最长选项定宽，手机上两两一行。`select[data-autosubmit]` 选中即提交，`data-clear` 列出要一并清空的字段 |
| 分页 | `<ui:pager page="${page}" path="/teacher/questions" unit="道"/>` | 保留当前查询参数，只换 `page` |
| 行内操作 | `.row-actions`，删除、停用用 `.btn-ghost.is-danger` | 写操作是 POST 表单，里面放 `<ui:csrf/>`；`form[data-confirm]` 提交前确认。`.is-danger` 平时和其他行内按钮一样是灰色，悬停才变红，确认框里的确认按钮是红色——列表每行都有删除时，不让一列红字压过内容 |
| 确认对话框 | `form[data-confirm="提示文字"]`（app.js 生成 `dialog.dialog`） | 不用浏览器原生 `confirm()`（有的环境会直接屏蔽，按钮像没反应）；确认按钮沿用被点按钮的文字，危险按钮（`.is-danger` / `.btn-danger`）触发时确认按钮是红色、默认聚焦“取消” |
| 说明弹出层 | `<ui:help label="掌握度怎么算">…</ui:help>`（`details.pop.pop-help`，问号图标按钮） | 放在 `.title-row` 里紧跟标题。规则、公式、统计口径都放这里，点开才看；同一条规则全站只在最相关的一页出现一次 |
| 弹出小表单 | `details.pop` › `summary` + `.pop-body` | 改名、加子项这类一两个字段的操作；同时只开一个，Esc 关闭，小屏改为行内展开 |
| 折叠区 | `details.disclosure` › `summary`（前面放 `<ui:icon name="chevron-right" cls="icon-sm"/>`） | 次要的长内容，例如导入失败的逐行明细；展开时箭头转 90° |
| 多项勾选 | `.check-grid` › `label.check` | 选课学生、判断题对错这类可点的选项块 |
| 选项编辑 | `.option-editor` › `.option-edit`（`.answer-pick` + `.option-letter` + `.input`） | 题目表单里勾正确答案，用绿色（正确）而不是红色 |
| 题目 | `.question` › `.question-meta` + `.stem` + `.options` › `.option` | 作答时选项用 `label.option` 包住 radio / checkbox |
| 题目信息行 | `.question-meta` › `.q-no`（题号）+ `.q-type`（题型小框）+ `.q-path`（课程 `<span class="sep">/</span>` 知识点）+ `.q-facts`（数据项，最后放状态标签） | 不同类别的信息分段排版，不靠空格隔开：`.q-facts` 靠右，数据项之间是细竖线；页头已经写过的信息（剩余题数、当前第几题）不在这里重复 |
| 作答页 | `.answer-layout` › `.answer-main`（`ol.paper.answer-paper`）+ `.answer-side`（`.countdown`、`.save-status`、`.answer-sheet` › `a.sheet-item`） | 学生作答（`static/js/answer.js`）：有脚本时一次只显示一题（加 `.is-paged`），上一题 / 下一题和答题卡切换；选中的选项浅蓝黑底；答题卡已答实心蓝黑、当前题外圈；最后 5 分钟倒计时用琥珀色（`--warn`）；只有“保存失败”这种出错提示用红色，作答过程中不出现批改红和绿色。窄屏（≤ 1100px）答题卡移到试题上方 |
| 试卷预览 | `ol.paper` › `li.question` + `.answer-key` | 已发布练习的只读试卷；标准答案用绿色（`--ok`），不用红色 |
| 抽题规则 | `.quota-list` › `fieldset.quota` | 随机组卷的一行规则（知识点、题型、难度、数量、删除），`static/js/practice.js` 负责增删行 |
| 表格里的输入框 | `.input-score`、`.col-check`、`.cell-nowrap`、`.row-actions.is-nowrap` | 试卷里逐题改分值、挑题时的勾选列；短词和行内按钮不折行 |
| 成绩页 | `.result-summary`（`.result-score` › `.score`、`.result-facts`）+ `ol.paper` › `li.question`（`.option.is-chosen` + `.option-tag`“我的选择”、`.my-answer`、`.analysis`） | 学生交卷后看（`student/result.jsp`）：截止前只有得分和自己的答案，没有对错、标准答案、解析（服务端就不给）；截止后选错的选项红圈 + 叉，正确选项红勾，每题下面 `.analysis` 写对错、正确答案（绿色）、得分；答错后支持“仅看错题”筛选与错题本直达 |
| 作答控件、判分后的选项 | `<ui:answerFields>`、`<ui:markedOptions>` | 作答页和今日复习共用同一套输入控件；成绩页和复习结果共用同一套批改痕迹（我的选择、红圈、叉、勾） |
| 错题本 | `ol.paper` › `li.question`（`.question-meta` 里放课程/知识点、错几次、状态标签、下次复习） | 填空、简答和没作答的题用 `.answer-compare` 把“我的答案”（白底，标签旁红叉）和“正确答案”（绿底）左右对照，窄屏上下排，答案是放大的宋体；作答过的选择 / 判断题用 `<ui:markedOptions>` 在选项上批改。题目还在没截止的练习里时只显示我的答案，不打叉、不显示答案，换成带锁图标的提示；“我已掌握”是行内 ghost 按钮加确认 |
| 今日复习 | `.panel.question` + `form.review-form`（`<ui:answerFields>` + “提交答案” / “跳过并查看答案”） | 一次一题；提交后上方显示上一题的批改结果（`.analysis` 里写对错、正确答案、下次复习），下方接着下一题；未作答禁止提交 |
| 首页概览 | `.stat-row` › `.stat`（`.stat-label` + `.stat-value`）、`.link-list` › `a.link-item`（行里自带按钮时用 `div.link-item.is-static`）、`.panel-foot` | 标题是当天日期，不写问候语。首页只放真实数据和入口：学生的“今天要做”（待复习错题、进行中的练习）、薄弱知识点和最近成绩；教师的待处理（待复核简答题、待审核 AI 题，整行可点）、管理员的账号 / 课程数和今天的 AI 调用量；没有待办时显示空状态，不写“即将开放”这类过时占位 |
| 掌握度 | `.mastery-summary` + 表格（一级知识点 `tr.is-group`、子知识点 `tr.is-child`）+ `.meter` | 条形用蓝黑色，不用红绿；状态标签：掌握较好 ok、一般 info、薄弱 warn（薄弱用琥珀色，不用红色） |
| AI 建议 | `.ai-note`（`.ai-note-head` 带 `bot` 图标与 `.ai-note-meta`“仅供参考”；`.is-waiting` 生成中、`.is-failed` 失败） | 浅蓝底（`--info-bg`），和教师给的正式分数、红笔批改区分开；AI 关掉（`applicationScope.aiEnabled` 为 false）时整块不渲染 |
| 简答题复核 | `.panel.question` › `ol.grade-list` › `li.grade-item`（`.grade-who`、`.my-answer`、`.ai-note`、`form.grade-form`） | 每道简答题一块面板，下面逐份答案；打分框 `.input-score` + “给分”，有 AI 建议时旁边是“采纳 AI 建议（x 分）” |
| AI 错因分析 | 错题本里 `.ai-note.ai-analysis` + `.remark`（错因类型） | 错因类型用手写批注；和答案一样，题目所在练习没截止时不显示 |
| 批改 | `.pen-circle`、`.pen-mark`（`#pen-cross` / `#pen-check`）、`.verdict`、`.remark`、`.score`、`.analysis` | 只在判分后出现；作答过程中页面上不能有红笔 |

状态标签颜色约定：

| 业务状态 | 标签 |
|---|---|
| 题目：已启用 / 待审核 / 已驳回 / 已停用 | ok / warn / err / off |
| 练习：草稿 / 已发布 / 已截止 / 已出分 | off / info / warn / ok |
| 作答：作答中 / 已交卷 / 待复核 / 已出分 | info / off / warn / ok |
| 学生端练习列表：未开始 / 进行中 / 已截止 / 已出分（`Practice.studentPhase`，学生看不到草稿，“已发布”对学生没有信息量） | off / info / warn / ok |
| 错题：复习中 / 已掌握 | warn / ok |

## 6. 文案

- 从用户角度命名：“错题本”“今日复习”，不写“wrong_item 列表”。
- 按钮写具体动作；成功后的提示说结果（“已导入 48 道题，跳过 2 道重复题”）。
- 错误信息说明原因和解决办法（“截止时间必须晚于现在，请重新选择。”）。
- AI 生成的内容旁边注明“由 AI 分析，仅供参考”。
- 页面不解释系统是怎么实现的。页头说明最多一句、不超过 30 字；能删就删。复习间隔、掌握度公式、统计口径这类规则放进 `<ui:help>`，不在多个页面重复。
- 空状态一句话说清“什么时候会有内容”，不顺带介绍别的功能。
- 语气平实，不卖萌（写“服务器错误”，不写“服务器开小差了”）。
- 用书面语，不用口语：写“暂无错题”“尚未加入任何课程”“请调整筛选条件”，不写“错题本还是空的”“你还没有选课”“换个条件看看”；按钮写“跳过并查看答案”“判为正确”，不写“不会，看答案”“我答对了”。
- 同一行不重复同一个信息：状态列已经是“已出分”，“我的成绩”列直接写分数，不再放一个“已出分”标签；作答时间列写了截止时间，状态旁就不再写“…截止”。
- 不展示非最终的数字：待复核的答卷只显示“待复核”，不显示客观题部分得分（列表、首页、成绩页都一样）。
- 并列的统计项（答对 / 答错 / 未作答）用 `.result-counts` 的细竖线隔开，不用空格。

## 7. 不要做

- 标题上方的小号大写英文标签、装饰性编号（01 / 02 / 03）。
- “你好，某某”这类问候语标题；每个面板标题旁都配一段说明文字。
- 同尺寸“图标 + 标题 + 一句话”的卡片网格当首页；面板里再套面板。
- 渐变文字、毛玻璃、大阴影、彩色粗左边框。
- 用 emoji 或 Unicode 符号当图标；图标统一用 `<ui:icon>`。
- 在批改以外的地方用红色，或在句子、标题上用手写体。
- 组件里直接写颜色值、字号；新增需要时先加令牌。

## 8. 第三方资源与许可

| 资源 | 来源 | 许可 |
|---|---|---|
| 图标 | Lucide 0.460.0（`static/icons/sprite.svg`，只收录用到的图标） | ISC，见 `static/icons/LUCIDE-LICENSE.txt` |
| 手写体 | Long Cang（google/fonts，子集化） | SIL OFL 1.1，见 `static/fonts/LongCang-OFL.txt` |

新增图标：从 `https://unpkg.com/lucide-static@0.460.0/icons/<name>.svg` 取出内容，作为 `<symbol id="<name>" viewBox="0 0 24 24">` 加进 `sprite.svg`。
