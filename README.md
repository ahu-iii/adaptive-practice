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

体验 Excel 导入：用 `teacher1` 登录，进入“题库 → Excel 导入”，课程选“Python 程序设计”（演示数据里只建了知识点、没有题），上传 `docs/samples/Python题目导入示例.xlsx`（36 道题，五种题型都有）。想看出错时的效果，上传同目录下的 `Python题目导入-含错误.xlsx`（34 行里 29 行有问题）：页面按问题归类汇总，还能下载错误报告，在原文件里改完直接重新上传。两份文件由 `scripts/gen-python-samples.py` 生成。

在 IDE 里运行时，也可以把 `src/main/resources/app.properties.example` 复制为 `app.properties` 来代替环境变量。

## 常用命令

```bash
mvn clean package     # 编译、跑单元测试、生成 target/adaptive-practice.war
mvn test              # 只跑单元测试
```

## 目录结构

```
pom.xml                         packaging=war，目标版本 Java 17
sql/schema.sql, demo-data.sql   建表与演示数据
docs/samples/                   Excel 导入示例文件
scripts/run-tomcat.sh           本地一键启动
src/main/java/com/blaise/practice/
  controller/   *Servlet：取参数 → 调 Service → 转发 JSP 或返回 JSON
  filter/       Encoding → Exception → Auth → Role（顺序在 web.xml 中定义）
  listener/     AppContextListener：连接池（后续加线程池和定时任务）
  service/      业务规则、状态校验、事务边界；BizException
  dao/          JDBC + PreparedStatement，一张表一个 DAO
  model/        实体与枚举
  util/         Env（配置）、DbUtil（连接池）、TxManager（事务）、JsonUtil、WebUtil
src/main/webapp/WEB-INF/jsp/    页面，浏览器不能直接访问
src/main/webapp/static/         css / js
```

## 界面设计

设计系统「红笔批改」：蓝黑墨水色的界面，只有批改和出错用红笔。规范见 [docs/design/DESIGN.md](docs/design/DESIGN.md)，启动后可以在 `/static/styleguide.html` 看到所有组件。页面用 `WEB-INF/tags` 里的 `<ui:app>`、`<ui:bare>`、`<ui:icon>` 标签搭骨架。

## 约定

- 配置和密钥只从环境变量（或本地 `app.properties`）读取，仓库里不出现任何密钥。
- 当前用户 id 一律从 Session 取；按 id 查、改、删时在 SQL 里同时校验数据归属。
- 全部使用 PreparedStatement，连接用 try-with-resources 关闭；事务用 `TxManager.inTx(...)`。
- 业务错误抛 `BizException`，由 ExceptionFilter 统一处理：AJAX 请求返回 `{code, msg, data}` JSON，页面请求跳错误页。

## 里程碑

- [x] M1 骨架：Maven WAR、分层包、schema.sql、登录、Filter 链、统一异常、HikariCP
- [x] M2 题库：课程、知识点、题目增删改查，分页筛选，Excel 导入
- [x] M3 练习：组卷、发布、试卷快照、自动保存、交卷并发控制、判分事务、自动交卷
- [ ] M4 错题本：自动收录、间隔复习、今日复习、掌握度
- [ ] M5 AI：Mock → 真实模型；AI 出题审核、简答题判分建议、错因分析、调用日志与额度
- [ ] M6 收尾：统计导出、扩展功能、单元测试、演示数据、报告
