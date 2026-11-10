# CLAUDE.md

错因驱动的自适应练习与复习系统（`adaptive-practice`），Blaise 一人完成的 Java Web 课设。教师维护题库、组卷发布练习；学生在线作答，系统自动判分，错题进错题本并按间隔复习。AI（出题、简答题判分建议、错因分析）是可关闭的增强层。

## 会话开始：先读 spec

需求以 Notion 页面 **📐 AI Wrong-Answer Notebook - Spec** 为准：
https://app.notion.com/p/AI-Wrong-Answer-Notebook-Spec-3ffd6477e2b481679e2eebdd00d65fea

凡是涉及功能、数据模型或业务规则的会话，开始时先用 Notion MCP 工具读取（`notion-fetch`，id `3ffd6477e2b481679e2eebdd00d65fea`）。页面是私有的，不要用 WebFetch。按任务读对应章节：状态机 §3、业务规则 §4、AI §5、数据库表 §8、页面清单 §9、开发顺序 §11、完成标准 §13。Notion 读不到时，按下面的摘要工作，并说明这一点。

spec 写完后项目改过名，**spec 和仓库不一致时以仓库为准**：
- 包名是 `com.blaise.practice`，不是 `com.blaise.wrongbook`；artifactId、WAR 名、访问路径都是 `adaptive-practice`，不是 `ai-wrongbook`。
- 数据库名 `adaptive_practice`。枚举值用 `sql/schema.sql` 里的英文值（例如题目状态 `PENDING_REVIEW/ENABLED/REJECTED/DISABLED`，错因 `CONCEPT/READING/CALCULATION/MEMORY/CARELESS`）。

## spec 要点速查

- **角色：** 管理员（用户、课程、指定任课教师）；教师（只限自己任教的课程）；学生（只限自己选的课程、自己的提交和错题）。
- **两层权限：** URL 级（`AuthFilter`，`RoleFilter` 管 `/admin/*`、`/teacher/*`、`/student/*`）+ 数据归属级，在 SQL 里校验（`WHERE q.id=? AND c.teacher_id=?`）。当前用户 id 一律从 Session 取。练习截止前学生看不到答案和解析，接口层也要拦，不能只在 JSP 里隐藏。
- **题目：** 被练习引用过的题不能物理删除，只能停用。发布练习时把每道题复制到 `practice_question.snapshot_json`，判分和历史成绩都用快照。
- **练习：** DRAFT →（至少 1 题、截止时间晚于现在）PUBLISHED →（定时任务）CLOSED →（简答题全部复核）SCORED。只有还没有学生开始作答时才能撤回为草稿。“进行中”由时间推出，不单独存。
- **作答记录：** 唯一键 `(practice_id, student_id)`。交卷用 `UPDATE … SET status='SUBMITTED' … WHERE id=? AND student_id=? AND status='IN_PROGRESS'`，影响 0 行就是已交过。自动保存（每 30 秒、切换题目时）upsert `answer_record`，只在 IN_PROGRESS 时允许。
- **判分事务（同一个事务）：** 更新 submission 状态 → 客观题得分 → upsert `wrong_item`（`ON DUPLICATE KEY UPDATE wrong_count=wrong_count+1`）→ 回写总分。多选：全对满分，少选一半，错选 0 分。填空：可配多个答案，比较前归一化（去首尾空格、全角转半角、英文忽略大小写）。
- **错题：** 复习间隔 1 → 2 → 4 → 7 → 15 天（写成配置）；连续答对 3 次变为已掌握；复习答错或再次做错，阶段重置为 1。
- **随机组卷：** 按“知识点 + 难度”配额，只抽已启用的题；题量不够时明确提示缺几道。
- **定时任务：** `AppContextListener` 持有 `ScheduledExecutorService`，每分钟：把到点练习改为已截止、把剩下的作答记录自动交卷并判分、把未完成的 AI 任务重新入队；`contextDestroyed` 里关闭。
- **AI：** 不进数据库事务，提交后交给独立线程池异步处理。产出一律先进“建议”字段或待审核状态，人工确认后生效。`AI_ENABLED=false` 时隐藏 AI，其余流程照常；`AI_MOCK=true` 用 `MockAiClient`。调用链 `AiClient` → `OpenAiCompatibleClient`（JDK `HttpClient` + Gson，不用 LangChain4j）/ `MockAiClient`。Prompt 放 `resources/prompts/<名称>_v<N>.txt`；每次调用写 `ai_call_log`，每日额度从这张表计数。学生答案放在分隔标记里，分数一律夹取到合法范围。
- **不做：** Spring、前后端分离框架、向量库/RAG、执行用户提交的代码。

## 进度

M1–M5 已完成：骨架与权限、题库、练习（组卷与试卷快照、作答与自动保存、交卷判分 `GradingService`、`DeadlineJob` 自动交卷、学生成绩页）、错题本（`WrongBookService`：错题本、今日复习、掌握度，复习规则在 `ReviewSchedule`，掌握度公式在 `KpMastery`）、AI（`ai/` 包 + `AiService` 统一调用和记日志，`AiTaskQueue` 异步线程池；简答题 AI 建议分与教师复核 `ShortAnswerService`、错因分析 `WrongAnalysisService`、AI 出题审核 `AiQuestionService`、管理员 AI 调用统计）。题目还在没截止的已发布练习里时，错题本不显示答案和 AI 错因分析、今日复习先跳过（`WrongItem.locked`）。

M5 的几条约定（代码里不一定一眼看得出）：
- AI 待办记在数据库（`answer_record` / `wrong_item` 的 `ai_status='PENDING'`），事务提交后和定时任务每分钟都调 `AiTaskQueue.kick()` 扫一遍入队，重启不丢；同一条用 key 去重。
- 没作答的简答题交卷时直接判 0 分、不用复核；作答了的等教师复核，只有满分才算答对，没满分的在整份答卷出分时进错题本。
- 今日复习里的简答题由学生对照参考答案自评（“我答对了 / 没答对”）。
- AI 出题任务进度只在内存里（`AiQuestionService.Job`），页面靠 `<ui:app refresh="2">` 自动刷新。
- 系统自动触发的调用 `ai_call_log.user_id` 为空，不计入个人额度；学生点“分析错因”、教师出题计入。

M6 已完成：教师统计与导出（`StatsService` / `StatsDao`，全班掌握度 `ClassMastery`）、管理员用户管理（停用即时失效靠 `UserService.isRevoked` + `AuthFilter`）、专项练习（`DrillService`，抽题规则在 `DrillPicker`，记录表 `drill_record`，计入掌握度）、演示数据（时间相对于导入当天）、报告 `docs/report/课程设计报告.md`。报告 9.3 节的 AI 出题采纳率和判分一致性还要等真实数据再填。里程碑清单在 `README.md`。

## 常用命令

```bash
mvn clean package            # 编译、跑测试、生成 target/adaptive-practice.war
mvn test                     # 只跑单元测试
scripts/run-it.sh            # 带数据库的集成测试（*IT.java，mvn -Pit test），用 adaptive_practice_test 库，每次重建
scripts/run-tomcat.sh        # 打包并在项目内独立 Tomcat（.tomcat/）运行：http://localhost:8090/adaptive-practice/
mysql -uroot -p < sql/schema.sql && mysql -uroot -p < sql/demo-data.sql   # 会删除并重建 adaptive_practice 库
```

演示账号（密码都是 `123456`）：`admin`、`teacher1`/`teacher2`、`student1`/`student2`。本地配置来自 `setenv.sh`（从 `setenv.sh.example` 复制，不进 git）。

## 技术栈与约定

- JDK 17、Tomcat 10.1、**只用 jakarta.\***（不要 javax.\*）、JSTL 3（`jakarta.tags.core`）、MySQL 8 utf8mb4、HikariCP、Gson、POI、jBCrypt、JUnit 5。
- 分层：`controller/*Servlet`（取参数 → 调 Service → 转发 JSP 或返回 JSON）→ `service/`（业务规则、状态校验、事务边界）→ `dao/`（一张表一个 DAO，JDBC）。实体和枚举放 `model/`。
- 全部 `PreparedStatement`；连接用 try-with-resources；事务用 `TxManager.inTx(...)`；配置用 `Env.get/require/getBoolean/getInt`；当前用户用 `WebUtil.currentUser(req)`。
- 写操作只用 POST，`CsrfFilter` 校验令牌：每个 POST 表单里放 `<ui:csrf/>`，AJAX 一律走 `app.js` 的 `api()`。Filter 顺序 Encoding → Exception → Auth → Csrf → Role。
- 新建或被重置密码的账号 `must_change_password=1`，`AuthFilter` 只放行 `/account/password` 和 `/logout`；演示账号是 0。登录限次在 `LoginThrottle`（内存，5 次锁 10 分钟），密码规则在 `PasswordRules`。
- 业务错误抛 `BizException`；`ExceptionFilter` 对 AJAX 返回 `{code, msg, data}`（`JsonUtil.Result`），对页面请求跳错误页。
- 仓库里不出现任何密钥，只从环境变量或本地 `app.properties` 读。
- 涉及事务、并发、数据归属的改动，在 `src/test/java/.../service/*IT.java` 里加集成测试（基类 `DbIntegration` 负责建库和测试数据）。
- 纯规则写单元测试：判分、复习间隔、AI 输出校验、角色与路径判断（参考 `RoleTest`）。
- 每完成一个模块提交一次，提交信息用中文写清楚做了什么，报告会引用开发过程。
- 文档、注释、界面文案都用中文。

## 界面

用项目自己的设计系统 **红笔批改**，不用全局的 ivory/clay 编辑风默认样式。规范见 `docs/design/DESIGN.md`；令牌和组件在 `src/main/webapp/static/css/app.css`（唯一的样式表）；启动后在 `/static/styleguide.html` 看全部组件。页面用 `WEB-INF/tags` 里的 `<ui:app>`、`<ui:bare>`、`<ui:icon>` 搭骨架。红色（`--pen`）只用于批改和出错。JSP 放在 `WEB-INF/jsp/` 下。
