# 错因驱动的自适应练习与复习系统

英文名：Error-Driven Adaptive Practice and Review System（仓库与部署名 `adaptive-practice`）

Java Web 课程设计：教师维护题库、组卷发布练习；学生在线作答，系统自动判分，把错题收进错题本，并按间隔复习计划推送复习。AI 辅助出题、简答题判分和错因分析，所有 AI 产出都要人工确认后才生效，关掉 AI 后系统照常可用。

技术栈：Maven + Tomcat 10.1 + 原生 Servlet/JSP（jakarta.\*，不用 Spring）+ MySQL 8 + HikariCP + Gson + Apache POI + jBCrypt。

## 本地运行

需要：JDK 17 及以上、Maven 3.9+、MySQL 8、Tomcat 10.1（macOS 可以 `brew install tomcat@10 mysql@8.4`）。

1. 建库并导入演示数据（会删除并重建 `adaptive_practice` 库）：

   ```bash
   mysql -uroot -p < sql/schema.sql
   mysql -uroot -p < sql/demo-data.sql
   ```

2. 配置环境变量（`setenv.sh` 不进 git）：

   ```bash
   cp setenv.sh.example setenv.sh   # 然后填写 DB_PASSWORD 等
   ```

3. 启动（打包 WAR，部署到项目内独立的 Tomcat 实例 `.tomcat/`，不影响系统里其他 Tomcat）：

   ```bash
   scripts/run-tomcat.sh
   ```

   打开 <http://localhost:8090/adaptive-practice/>。端口可以用 `PORT=8081 scripts/run-tomcat.sh` 修改。

演示账号（密码都是 `123456`）：`admin`（管理员）、`teacher1` / `teacher2`（教师）、`student1` / `student2`（学生）。

已有旧版本的库、不想重建时，执行 `mysql -uroot -p < sql/upgrade-m6.sql`（只加 M6 的专项练习记录表）和 `mysql -uroot -p < sql/upgrade-password.sql`（用户表加“登录后必须先改密码”标记）。

### 演示路线

演示数据都放在“Java Web 程序设计”里，时间相对于导入当天，哪天导入都能直接演示：

- `teacher1`：“统计与导出”看两份练习的正确率（可展开每题）、全班知识点掌握度、高频错题，导出 Excel；“简答题复核”里有 AI 建议分和复核记录；“AI 出题审核”有一道待审核的题（AI 开着时才显示入口）。
- `student1`（张三）：“练习”里“第一次小测”已出分，“第二次小测”正在进行，可以现场作答、刷新不丢、开两个标签页同时交卷；“今日复习”有到期的题（含简答题自评），另一道错题在进行中的练习里，先锁着不显示答案；“掌握度”页每个知识点都能点“专项练习”。
- `student2`（李四）：截止时被自动交卷的答卷，错题本里有 AI 错因分析。
- `admin`：“用户管理”新建、停用账号（停用后对方已登录的会话立即失效），“AI 调用统计”有历史记录。

体验 Excel 导入：用 `teacher1` 登录，进入“题库 → Excel 导入”，课程选“Python 程序设计”（演示数据里只建了知识点、没有题），上传 `docs/samples/Python题目导入示例.xlsx`（36 道题，五种题型都有）。想看出错时的效果，上传同目录下的 `Python题目导入-含错误.xlsx`（34 行里 29 行有问题）：页面按问题归类汇总，还能下载错误报告，在原文件里改完直接重新上传。两份文件由 `scripts/gen-python-samples.py` 生成。

在 IDE 里运行时，也可以把 `src/main/resources/app.properties.example` 复制为 `app.properties` 来代替环境变量。

### AI 功能

AI 是可关闭的增强层，所有 AI 产出都先进“建议”或“待审核”，人确认后才生效：

| 功能 | 在哪里 | 说明 |
|---|---|---|
| 简答题判分建议 | 教师“简答题复核” | 交卷后异步给建议分、得分点和缺失点；教师一键采纳或改分，全部复核完自动出分 |
| 错因分析 | 学生“错题本” | 错题收录后自动分析（`AI_AUTO_ANALYZE`），也可以手动点；结果缓存，同一道错题只分析一次 |
| AI 出题 | 教师“AI 出题审核” | 选知识点、题型、难度、数量（最多 10 道），生成的题逐题校验后进入待审核，通过后才能组卷 |
| 调用统计 | 管理员“AI 调用统计” | 每次调用都记日志（功能、模型、提示词版本、Token、耗时、成败），每日额度从日志计数 |

### 统计、专项练习、用户管理（M6）

| 功能 | 在哪里 | 说明 |
|---|---|---|
| 统计与导出 | 教师“统计与导出” | 按课程看练习正确率（含每题）、全班知识点掌握度、高频错题；导出一个三工作表的 Excel |
| 专项练习 | 学生“掌握度”每行的“专项练习” | 从这个知识点抽已启用的客观题，一轮 `DRILL_SIZE` 道（默认 5）：没做过的 → 错过的 → 其余，难度从比当前水平高一级的开始；不出还在没截止练习里的题；答错进错题本，结果计入掌握度 |
| 用户管理 | 管理员“用户管理” | 新建账号、改姓名、停用 / 启用、重置密码（初始密码 `DEFAULT_PASSWORD`，默认 123456）；不能停用自己 |
| 账号安全 | 侧栏“修改密码”、登录页 | 新建或被重置的账号登录后必须先改密码（8–64 位，含字母和数字）；同一用户名连错 5 次锁 10 分钟；所有 POST 带 CSRF 令牌，退出登录只收 POST |

在 `setenv.sh` 里配置：

- `AI_ENABLED=false`：AI 入口全部隐藏，其余流程照常（简答题照样复核，只是没有建议分）。
- `AI_MOCK=true`：用模拟模型，不联网、不花钱，生成的内容带“【模拟】”字样，开发和答辩兜底用。
- 接真实模型：`AI_MOCK=false`，再填 `LLM_BASE_URL`、`LLM_MODEL`、`LLM_API_KEY`（OpenAI 兼容接口，DeepSeek 是 `https://api.deepseek.com`）。密钥只放在 `setenv.sh`，不要提交。
- 其他可选项（超时、线程数、每日额度）见 `setenv.sh.example`。

## 常用命令

```bash
mvn clean package     # 编译、跑单元测试、生成 target/adaptive-practice.war
mvn test              # 只跑单元测试
scripts/run-it.sh     # 带数据库的集成测试（13 个场景），用单独的 adaptive_practice_test 库，不碰开发库
```

## 目录结构

```
pom.xml                         packaging=war，目标版本 Java 17
sql/schema.sql, demo-data.sql   建表与演示数据；upgrade-m6.sql、upgrade-password.sql 给已有的库补表和列
docs/report/                    课程设计报告（Markdown，图用 mermaid）
docs/samples/                   Excel 导入示例文件
scripts/run-tomcat.sh           本地一键启动
src/main/java/com/blaise/practice/
  controller/   *Servlet：取参数 → 调 Service → 转发 JSP 或返回 JSON
  filter/       Encoding → Exception → Auth → Role（顺序在 web.xml 中定义）
  listener/     AppContextListener：连接池、AI 任务线程池、每分钟一次的定时任务
  service/      业务规则、状态校验、事务边界；BizException
  dao/          JDBC + PreparedStatement，一张表一个 DAO
  model/        实体与枚举
  ai/           AiClient（OpenAiCompatibleClient / MockAiClient）、PromptLoader、AiOutputValidator
  util/         Env（配置）、DbUtil（连接池）、TxManager（事务）、JsonUtil、WebUtil
src/main/resources/prompts/     提示词模板，文件名带版本号（grade_short_v1.txt 等）
src/main/webapp/WEB-INF/jsp/    页面，浏览器不能直接访问
src/main/webapp/static/         css / js
```

## 界面设计

设计系统「红笔批改」：蓝黑墨水色的界面，只有批改和出错用红笔。规范见 [docs/design/DESIGN.md](docs/design/DESIGN.md)，启动后可以在 `/static/styleguide.html` 看到所有组件。页面用 `WEB-INF/tags` 里的 `<ui:app>`、`<ui:bare>`、`<ui:icon>` 标签搭骨架。

## 约定

- 配置和密钥只从环境变量（或本地 `app.properties`）读取，仓库里不出现任何密钥。
- 当前用户 id 一律从 Session 取；按 id 查、改、删时在 SQL 里同时校验数据归属。
- 全部使用 PreparedStatement，连接用 try-with-resources 关闭；事务用 `TxManager.inTx(...)`。
- 写操作一律 POST，并带 CSRF 令牌：表单里放 `<ui:csrf/>`，AJAX 用 `app.js` 的 `api()`（自动带 `X-CSRF-Token`）；`CsrfFilter` 统一校验。
- 业务错误抛 `BizException`，由 ExceptionFilter 统一处理：AJAX 请求返回 `{code, msg, data}` JSON，页面请求跳错误页。

## 集成测试

`scripts/run-it.sh`（或先 `source setenv.sh` 再 `mvn -Pit test`）连真实的 MySQL，走真实的 Service、DAO 和事务。数据库账号读 `setenv.sh`，库名在 `DB_URL` 的库名后面加 `_test`；每次运行按 `sql/schema.sql` 把测试库删掉重建，每个测试前清空所有表、重新放一份最小数据。账号需要有建库和建触发器的权限。AI 在这个 profile 里强制关闭。

| 测试类 | 场景 |
|---|---|
| `SubmitRaceIT` | 8 个线程同时点“开始作答”只有一条作答记录；8 个线程同时交卷只成功一次、其余 409、错题只记一次；手动交卷和自动交卷撞车只有一方成功 |
| `GradingTransactionIT` | 交卷判分的分数和错题本；判分中途出错（用触发器让写错题本失败）整个事务回滚、答卷回到作答中；交卷后自动保存被拒绝；到截止时间定时任务自动交卷并出分，再跑一轮不重复判分 |
| `AccessControlIT` | 教师乙看、改、停用、删除教师甲的题都是 404；教师乙动不了教师甲的练习，也不能把甲的题加进自己的试卷；没选课的学生什么都看不到；学生拿不到别人的成绩；截止前的成绩页数据不含答案、解析和对错；发布后改题不影响已发布的试卷 |

只跑一组：`scripts/run-it.sh -Dtest=SubmitRaceIT`。每个场景跑完在控制台打一行“通过 / 失败 + 场景名”。

## 里程碑

- [x] M1 骨架：Maven WAR、分层包、schema.sql、登录、Filter 链、统一异常、HikariCP
- [x] M2 题库：课程、知识点、题目增删改查，分页筛选，Excel 导入
- [x] M3 练习：组卷、发布、试卷快照、自动保存、交卷并发控制、判分事务、自动交卷
- [x] M4 错题本：自动收录、间隔复习、今日复习、掌握度
- [x] M5 AI：Mock → 真实模型；AI 出题审核、简答题判分建议、错因分析、调用日志与额度
- [x] M6 收尾：统计导出、用户管理、扩展功能（专项练习）、单元测试、演示数据、报告（[docs/report/课程设计报告.md](docs/report/课程设计报告.md)）
