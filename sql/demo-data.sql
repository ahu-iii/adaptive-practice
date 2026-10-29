-- 演示数据。先执行 schema.sql，再执行本文件：
--   mysql -uroot -p < sql/schema.sql
--   mysql -uroot -p < sql/demo-data.sql
-- 所有演示账号的密码都是 123456（BCrypt 哈希，cost=10）。

-- 不依赖 mysql 客户端的默认字符集（有的机器默认 latin1，会把中文存成乱码）
SET NAMES utf8mb4;

USE adaptive_practice;

INSERT INTO `user` (id, username, password_hash, real_name, role) VALUES
    (1, 'admin',    '$2a$10$x3qEO5X4o5uh4sXTUGWOmOdJ0G8tI.mUc654UkxOBuNqnWawyI3wW', '系统管理员', 'ADMIN'),
    (2, 'teacher1', '$2a$10$x3qEO5X4o5uh4sXTUGWOmOdJ0G8tI.mUc654UkxOBuNqnWawyI3wW', '王老师',     'TEACHER'),
    (3, 'teacher2', '$2a$10$x3qEO5X4o5uh4sXTUGWOmOdJ0G8tI.mUc654UkxOBuNqnWawyI3wW', '李老师',     'TEACHER'),
    (4, 'student1', '$2a$10$x3qEO5X4o5uh4sXTUGWOmOdJ0G8tI.mUc654UkxOBuNqnWawyI3wW', '张三',       'STUDENT'),
    (5, 'student2', '$2a$10$x3qEO5X4o5uh4sXTUGWOmOdJ0G8tI.mUc654UkxOBuNqnWawyI3wW', '李四',       'STUDENT');

-- teacher2 有自己的课程，用来演示“教师只能看自己课程的数据”
INSERT INTO course (id, name, description, teacher_id) VALUES
    (1, 'Java Web 程序设计', 'Servlet、JSP、JDBC 与 MVC 分层', 2),
    (2, '数据库原理',         '关系模型、SQL 与事务',           3),
    (3, 'Python 程序设计',    'Python 基础语法、数据结构、函数、面向对象与异常处理', 2);

INSERT INTO course_student (course_id, student_id) VALUES
    (1, 4), (1, 5), (2, 4), (3, 4), (3, 5);

INSERT INTO knowledge_point (id, course_id, parent_id, name, sort) VALUES
    (1, 1, NULL, 'Servlet 基础',     1),
    (2, 1, 1,    'Servlet 生命周期', 1),
    (3, 1, 1,    'Filter 与 Listener', 2),
    (4, 1, NULL, 'JDBC',             2),
    (5, 1, 4,    'PreparedStatement 与 SQL 注入', 1),
    (6, 2, NULL, '事务',             1),
    (7, 2, 6,    '隔离级别',         1),
    -- Python 程序设计：只建知识点不建题，用 docs/samples/ 里的 Excel 演示批量导入
    (8,  3, NULL, '基础语法',         1),
    (9,  3, 8,    '变量与数据类型',   1),
    (10, 3, 8,    '运算符与表达式',   2),
    (11, 3, 8,    '字符串',           3),
    (12, 3, NULL, '流程控制',         2),
    (13, 3, 12,   '条件语句',         1),
    (14, 3, 12,   '循环',             2),
    (15, 3, NULL, '数据结构',         3),
    (16, 3, 15,   '列表与元组',       1),
    (17, 3, 15,   '字典与集合',       2),
    (18, 3, NULL, '函数',             4),
    (19, 3, 18,   '函数定义与参数',   1),
    (20, 3, 18,   '作用域与匿名函数', 2),
    (21, 3, NULL, '面向对象',         5),
    (22, 3, 21,   '类与对象',         1),
    (23, 3, 21,   '继承',             2),
    (24, 3, NULL, '异常与文件',       6),
    (25, 3, 24,   '异常处理',         1),
    (26, 3, 24,   '文件操作',         2);

INSERT INTO question (id, course_id, kp_id, type, stem, options_json, answer, analysis, difficulty, status, source, created_by) VALUES
    (1, 1, 2, 'SINGLE', 'Servlet 的 init() 方法默认在什么时候被调用？',
        '[{"key":"A","text":"每次请求到来时"},{"key":"B","text":"第一次被请求时"},{"key":"C","text":"Tomcat 关闭时"},{"key":"D","text":"每次 Session 创建时"}]',
        'B', '默认懒加载，第一次请求时实例化并调用 init()；配置 load-on-startup 后改为启动时调用。', 1, 'ENABLED', 'MANUAL', 2),
    (2, 1, 3, 'MULTIPLE', '下面哪些是 Filter 的典型用途？',
        '[{"key":"A","text":"统一设置字符编码"},{"key":"B","text":"登录校验"},{"key":"C","text":"渲染 JSP 页面"},{"key":"D","text":"统一异常处理"}]',
        'A,B,D', 'Filter 在 Servlet 之前/之后拦截请求，适合做横切逻辑；渲染页面是 Servlet/JSP 的职责。', 2, 'ENABLED', 'MANUAL', 2),
    (3, 1, 5, 'JUDGE', '使用 PreparedStatement 并用 ? 占位符传参，可以防止 SQL 注入。',
        NULL, 'T', '参数作为数据传给数据库，不会被当作 SQL 语句的一部分解析。', 1, 'ENABLED', 'MANUAL', 2),
    (4, 1, 2, 'BLANK', 'Servlet 处理完请求后，Tomcat 关闭前会调用的方法是 ____()。',
        NULL, '[["destroy"]]', '生命周期：init → service → destroy。', 1, 'ENABLED', 'MANUAL', 2),
    (5, 1, 5, 'SHORT', '简述为什么拼接 SQL 字符串会导致 SQL 注入，并说明如何避免。',
        NULL, '要点：用户输入被当作 SQL 语法解析；使用 PreparedStatement 参数化查询；对输入做校验；最小权限账号。',
        NULL, 2, 'ENABLED', 'MANUAL', 2),
    (6, 2, 7, 'SINGLE', 'MySQL InnoDB 的默认事务隔离级别是？',
        '[{"key":"A","text":"READ UNCOMMITTED"},{"key":"B","text":"READ COMMITTED"},{"key":"C","text":"REPEATABLE READ"},{"key":"D","text":"SERIALIZABLE"}]',
        'C', 'InnoDB 默认 REPEATABLE READ。', 1, 'ENABLED', 'MANUAL', 3);

-- ====================================================================================
-- M6 演示数据：让统计页、错题本、今日复习、掌握度、专项练习、AI 调用统计一打开就有内容。
-- 全部放在“Java Web 程序设计”（teacher1，学生张三、李四）；“Python 程序设计”仍然留空，演示 Excel 导入。
--
-- 时间都相对于执行脚本的那一天（CURDATE()），哪天导入都能演示“已截止的历史练习”“进行中的练习”“今天要复习”。
-- 应用里的“现在”由 Java 传入（LocalDateTime.now()），这里用 MySQL 的日期，两者都取本机系统时区，
-- 所以 MySQL 和 Tomcat 要跑在同一台机器上（本地演示正是这样）。
-- ====================================================================================

SET @d0 = CURDATE();

INSERT INTO knowledge_point (id, course_id, parent_id, name, sort) VALUES
    (27, 1, 1, 'Session 与 Cookie', 3),
    (28, 1, 4, '事务与连接池',     2);

INSERT INTO question (id, course_id, kp_id, type, stem, options_json, answer, analysis, difficulty, status, source, created_by) VALUES
    (7, 1, 2, 'SINGLE', 'Tomcat 默认为同一个 Servlet 类创建几个实例？',
        '[{"key":"A","text":"每个请求一个"},{"key":"B","text":"每个 Session 一个"},{"key":"C","text":"只有一个，所有请求的线程共用它"},{"key":"D","text":"每个线程一个"}]',
        'C', 'Servlet 是单实例多线程的：容器只创建一个实例，每个请求由一个线程调用它的 service()。', 2, 'ENABLED', 'MANUAL', 2),
    (8, 1, 2, 'JUDGE', '因为每个请求都由单独的线程处理，所以可以把当前请求的数据放在 Servlet 的成员变量里。',
        NULL, 'F', '所有线程共用同一个 Servlet 实例，成员变量会被并发请求互相覆盖；请求相关的数据放在局部变量或 request 里。', 2, 'ENABLED', 'MANUAL', 2),
    (9, 1, 3, 'SINGLE', '多个 Filter 拦截同一个地址时，执行顺序由什么决定？',
        '[{"key":"A","text":"Filter 类名的字母顺序"},{"key":"B","text":"web.xml 里 filter-mapping 出现的先后顺序"},{"key":"C","text":"随机"},{"key":"D","text":"由目标 Servlet 决定"}]',
        'B', '用 web.xml 配置时按 filter-mapping 的先后顺序组成 Filter 链；本项目就是这样固定 Encoding → Exception → Auth → Role 的顺序。', 1, 'ENABLED', 'MANUAL', 2),
    (10, 1, 3, 'BLANK', '在 Filter 里把请求交给下一个 Filter（或最终的 Servlet），要调用 FilterChain 的 ____ 方法。',
        NULL, '[["doFilter","doFilter()"]]', '不调用 chain.doFilter(req, resp)，请求就停在这个 Filter 里，后面的 Filter 和 Servlet 都不会执行。', 2, 'ENABLED', 'MANUAL', 2),
    (11, 1, 3, 'SINGLE', '实现 ServletContextListener 时，应用关闭前关闭连接池、线程池应该写在哪个方法里？',
        '[{"key":"A","text":"contextInitialized"},{"key":"B","text":"contextDestroyed"},{"key":"C","text":"sessionDestroyed"},{"key":"D","text":"Servlet 的 destroy"}]',
        'B', 'contextInitialized 在应用启动时调用，contextDestroyed 在应用关闭时调用，资源的创建和释放成对放在这两个方法里。', 3, 'ENABLED', 'MANUAL', 2),
    (12, 1, 27, 'MULTIPLE', '下面关于 Session 的说法，正确的是？',
        '[{"key":"A","text":"Session 的数据保存在服务器端"},{"key":"B","text":"浏览器通常靠名为 JSESSIONID 的 Cookie 找到自己的 Session"},{"key":"C","text":"调用 session.invalidate() 会让 Session 立即失效"},{"key":"D","text":"Session 的数据默认保存在浏览器的 localStorage 里"}]',
        'A,B,C', 'Session 存在服务器内存里，浏览器只保存一个 Session ID（默认放在 JSESSIONID Cookie 里）。', 2, 'ENABLED', 'MANUAL', 2),
    (13, 1, 27, 'JUDGE', '登录成功后调用 request.changeSessionId() 换一个 Session ID，可以防御会话固定攻击。',
        NULL, 'T', '攻击者事先塞给受害者的 Session ID 在登录后就作废了。本项目的 AuthServlet 就是这样做的。', 1, 'ENABLED', 'MANUAL', 2),
    (14, 1, 5, 'SINGLE', '下面哪种写法有 SQL 注入风险？',
        '[{"key":"A","text":"ps.setString(1, name)"},{"key":"B","text":"\\"SELECT * FROM user WHERE name = ''\\" + name + \\"''\\""},{"key":"C","text":"SQL 里用 ? 占位，再用 PreparedStatement 传参"},{"key":"D","text":"id 用 ps.setLong(1, id) 传入"}]',
        'B', '把用户输入直接拼进 SQL 字符串，输入里的引号会改变 SQL 的结构。', 2, 'ENABLED', 'MANUAL', 2),
    (15, 1, 5, 'BLANK', '给 PreparedStatement 的第 1 个占位符设置字符串参数用 ps.____(1, name)；执行查询并拿到结果集用 ps.____()。',
        NULL, '[["setString"],["executeQuery"]]', 'setXxx 按类型设置参数；查询用 executeQuery() 返回 ResultSet，增删改用 executeUpdate() 返回影响的行数。', 3, 'ENABLED', 'MANUAL', 2),
    (16, 1, 28, 'SINGLE', 'JDBC 连接的自动提交（autoCommit）默认是？',
        '[{"key":"A","text":"开启，每条 SQL 执行完自动提交"},{"key":"B","text":"关闭"},{"key":"C","text":"取决于数据库"},{"key":"D","text":"只对查询开启"}]',
        'A', '默认开启。要把几条 SQL 放进一个事务，先 setAutoCommit(false)，最后 commit()。', 1, 'ENABLED', 'MANUAL', 2),
    (17, 1, 28, 'MULTIPLE', '用 JDBC 手动管理事务时，下面哪些做法是对的？',
        '[{"key":"A","text":"开始前调用 setAutoCommit(false)"},{"key":"B","text":"全部成功后调用 commit()"},{"key":"C","text":"出现异常时调用 rollback()"},{"key":"D","text":"事务里的每条 SQL 各用一个新连接"}]',
        'A,B,C', '事务绑定在连接上，同一个事务里的 SQL 必须用同一个连接。本项目的 TxManager 把连接放在 ThreadLocal 里，DAO 拿到的是同一个。', 3, 'ENABLED', 'MANUAL', 2),
    (18, 1, 28, 'JUDGE', '使用 HikariCP 这类连接池时，调用 connection.close() 是把连接还给连接池，而不是断开数据库连接。',
        NULL, 'T', '连接池返回的是包装过的连接，close() 只是归还；所以用完一定要关（try-with-resources），否则连接会被耗尽。', 2, 'ENABLED', 'MANUAL', 2),
    (19, 1, 28, 'SHORT', '交卷时要更新答卷状态、写每题得分、收录错题、回写总分。说明为什么这几步要放在同一个数据库事务里。',
        NULL, '要点：几步要么全部成功要么全部不做，避免出现“已交卷但没有分数”“有分数但错题没收录”这类不一致；任何一步失败整体回滚，学生可以重新交卷；配合带状态条件的 UPDATE，并发交卷时只有一次能成功。',
        NULL, 3, 'ENABLED', 'MANUAL', 2),
    -- AI 出题审核：一道待审核的题（AI 关掉时“AI 出题审核”入口不显示，不影响其他演示）
    (20, 1, 27, 'SINGLE', 'HttpSession 默认多久没有访问就会过期（Tomcat 默认配置）？',
        '[{"key":"A","text":"5 分钟"},{"key":"B","text":"30 分钟"},{"key":"C","text":"24 小时"},{"key":"D","text":"永不过期"}]',
        'B', 'Tomcat 的 conf/web.xml 里 session-timeout 默认是 30（分钟），应用的 web.xml 可以覆盖。', 2, 'PENDING_REVIEW', 'AI', 2);

-- ---------- 练习 2：已出分的历史练习（6 天前开始，4 天前截止）----------
INSERT INTO practice (id, course_id, title, start_at, end_at, status, created_by, published_at) VALUES
    (2, 1, 'Java Web 第一次小测', TIMESTAMP(@d0 - INTERVAL 6 DAY, '19:00:00'), TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'),
        'SCORED', 2, TIMESTAMP(@d0 - INTERVAL 6 DAY, '18:30:00')),
-- ---------- 练习 3：进行中（昨天开始，3 天后截止），没人作答过，现场演示作答、自动保存、双标签页交卷 ----------
    (3, 1, 'Java Web 第二次小测', TIMESTAMP(@d0 - INTERVAL 1 DAY, '08:00:00'), TIMESTAMP(@d0 + INTERVAL 3 DAY, '22:00:00'),
        'PUBLISHED', 2, TIMESTAMP(@d0 - INTERVAL 1 DAY, '07:50:00'));

-- 试卷快照：和发布练习时 Java 写入的格式一致（QuestionSnapshot 的字段）
INSERT INTO practice_question (practice_id, seq, question_id, score, snapshot_json)
SELECT x.practice_id, x.seq, q.id, x.score,
       JSON_OBJECT('questionId', q.id, 'type', q.type, 'stem', q.stem,
                   'options', COALESCE(q.options_json, JSON_ARRAY()), 'answer', q.answer, 'analysis', q.analysis,
                   'score', x.score, 'kpId', q.kp_id,
                   'kpName', CASE WHEN p.id IS NULL THEN kp.name ELSE CONCAT(p.name, ' / ', kp.name) END,
                   'difficulty', q.difficulty)
FROM (
    SELECT 2 AS practice_id, 1 AS seq, 1 AS question_id, 5.0 AS score
    UNION ALL SELECT 2, 2, 2, 5.0
    UNION ALL SELECT 2, 3, 3, 5.0
    UNION ALL SELECT 2, 4, 4, 5.0
    UNION ALL SELECT 2, 5, 7, 5.0
    UNION ALL SELECT 2, 6, 9, 5.0
    UNION ALL SELECT 2, 7, 12, 5.0
    UNION ALL SELECT 2, 8, 14, 5.0
    UNION ALL SELECT 2, 9, 5, 10.0
    UNION ALL SELECT 3, 1, 4, 5.0
    UNION ALL SELECT 3, 2, 8, 5.0
    UNION ALL SELECT 3, 3, 10, 5.0
    UNION ALL SELECT 3, 4, 13, 5.0
    UNION ALL SELECT 3, 5, 16, 5.0
    UNION ALL SELECT 3, 6, 19, 10.0
) x
JOIN question q ON q.id = x.question_id
JOIN knowledge_point kp ON kp.id = q.kp_id
LEFT JOIN knowledge_point p ON p.id = kp.parent_id;

-- 作答记录：张三手动交卷，简答题经 AI 建议后由王老师复核给 8 分；李四没交，截止时被自动交卷（auto_submitted = 1）
INSERT INTO submission (id, practice_id, student_id, status, started_at, submitted_at, auto_submitted,
                        objective_score, subjective_score, total_score) VALUES
    (1, 2, 4, 'GRADED', TIMESTAMP(@d0 - INTERVAL 5 DAY, '19:40:00'), TIMESTAMP(@d0 - INTERVAL 5 DAY, '20:10:00'), 0, 32.5, 8.0, 40.5),
    (2, 2, 5, 'GRADED', TIMESTAMP(@d0 - INTERVAL 4 DAY, '21:30:00'), TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'), 1, 20.0, 0.0, 20.0);

-- 每题答案（格式同 AnswerRules.normalize）：单选 B、多选 A,C、判断 T/F、填空 JSON 数组、简答原文；没作答为 NULL
INSERT INTO answer_record (submission_id, question_id, answer, is_correct, score, ai_status, ai_score, ai_comment,
                           final_score, reviewed_by, reviewed_at) VALUES
    (1, 1, 'B',          1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (1, 2, 'A,B',        0, 2.5, 'NONE', NULL, NULL, 2.5, NULL, NULL),
    (1, 3, 'T',          1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (1, 4, '["init"]',   0, 0.0, 'NONE', NULL, NULL, 0.0, NULL, NULL),
    (1, 7, 'C',          1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (1, 9, 'B',          1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (1, 12, 'A,B,C',     1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (1, 14, 'B',         1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (1, 5, '用户输入的内容被直接拼进 SQL 字符串，数据库会把其中的引号、OR 1=1 这类内容当成 SQL 语法执行。应该用 PreparedStatement，用 ? 占位，参数通过 setString 等方法传进去。',
        0, NULL, 'DONE', 8.0,
        '{"hit_points":["说明了拼接的输入会被当作 SQL 语法解析","给出了 PreparedStatement 参数化查询"],"missing_points":["没有提到输入校验和数据库账号最小权限"],"comment":"原因和主要防御方法都说清楚了，少了两条辅助措施。"}',
        8.0, 2, TIMESTAMP(@d0 - INTERVAL 4 DAY, '09:30:00')),
    (2, 1, 'A',          0, 0.0, 'NONE', NULL, NULL, 0.0, NULL, NULL),
    (2, 2, 'A,B,D',      1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (2, 3, 'T',          1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (2, 4, '["destroy"]', 1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (2, 7, 'A',          0, 0.0, 'NONE', NULL, NULL, 0.0, NULL, NULL),
    (2, 9, NULL,         0, 0.0, 'NONE', NULL, NULL, 0.0, NULL, NULL),
    (2, 12, 'A,D',       0, 0.0, 'NONE', NULL, NULL, 0.0, NULL, NULL),
    (2, 14, 'B',         1, 5.0, 'NONE', NULL, NULL, 5.0, NULL, NULL),
    (2, 5, NULL,         0, 0.0, 'NONE', NULL, NULL, 0.0, NULL, NULL);

-- 错题本：做错（含少选、没作答、简答没满分）的题。复习进度各不相同：
-- 张三：第 2 题复习过一次（第 2 阶段，今天到期）；第 4 题在进行中的练习 3 里，今天到期但先锁着；第 5 题（简答）今天到期，对照参考答案自评。
-- 李四：第 1 题已经连续答对 2 次（3 天后再复习）；第 7、9、12 题和第 5 题今天到期。
INSERT INTO wrong_item (id, student_id, question_id, course_id, wrong_count, status, review_stage, correct_streak,
                        next_review_at, last_wrong_at, ai_status, ai_error_type, ai_analysis) VALUES
    (1, 4, 2, 1, 1, 'REVIEWING', 2, 1, @d0, TIMESTAMP(@d0 - INTERVAL 5 DAY, '20:10:00'), 'DONE', 'CONCEPT',
        '{"explanation":"你选了 A、B，漏了 D。统一异常处理也是 Filter 的典型用途：在 chain.doFilter() 外面包一层 try-catch，所有 Servlet 抛出的异常都能在一处处理。","tip":"判断一件事适不适合放进 Filter，看它是不是“每个请求都要做、和具体业务无关”。"}'),
    (2, 4, 4, 1, 1, 'REVIEWING', 1, 0, @d0 - INTERVAL 4 DAY, TIMESTAMP(@d0 - INTERVAL 5 DAY, '20:10:00'), 'NONE', NULL, NULL),
    (3, 4, 5, 1, 1, 'REVIEWING', 1, 0, @d0 - INTERVAL 3 DAY, TIMESTAMP(@d0 - INTERVAL 4 DAY, '09:30:00'), 'NONE', NULL, NULL),
    (4, 5, 1, 1, 1, 'REVIEWING', 3, 2, @d0 + INTERVAL 3 DAY, TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'), 'NONE', NULL, NULL),
    (5, 5, 7, 1, 1, 'REVIEWING', 1, 0, @d0 - INTERVAL 3 DAY, TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'), 'NONE', NULL, NULL),
    (6, 5, 9, 1, 1, 'REVIEWING', 1, 0, @d0 - INTERVAL 3 DAY, TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'), 'NONE', NULL, NULL),
    (7, 5, 12, 1, 1, 'REVIEWING', 1, 0, @d0 - INTERVAL 3 DAY, TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'), 'DONE', 'READING',
        '{"explanation":"你选了 A 和 D。D 说 Session 数据保存在浏览器的 localStorage 里，和 A“保存在服务器端”是矛盾的，两个都选说明没有逐项核对。","tip":"多选题选完后把每个选项和其他选项对照一遍，互相矛盾的不可能同时对。"}'),
    (8, 5, 5, 1, 1, 'REVIEWING', 1, 0, @d0 - INTERVAL 3 DAY, TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:00'), 'NONE', NULL, NULL);

INSERT INTO review_log (wrong_item_id, answer, is_correct, created_at) VALUES
    (1, 'A,B,D', 1, TIMESTAMP(@d0 - INTERVAL 2 DAY, '21:05:00')),
    (4, 'B',     1, TIMESTAMP(@d0 - INTERVAL 3 DAY, '20:15:00')),
    (4, 'B',     1, TIMESTAMP(@d0 - INTERVAL 1 DAY, '20:40:00'));

-- AI 调用日志：管理员“AI 调用统计”页的历史记录（模拟模式下的模型名是 mock）
INSERT INTO ai_call_log (user_id, feature, model, prompt_version, input_tokens, output_tokens, latency_ms, status, error_msg, created_at) VALUES
    (NULL, 'GRADE_SHORT',   'deepseek-flash', 'grade_short_v1',   412, 138, 1420, 'SUCCESS', NULL, TIMESTAMP(@d0 - INTERVAL 5 DAY, '20:10:05')),
    (NULL, 'ANALYZE_WRONG', 'deepseek-flash', 'analyze_wrong_v1', 438, 251, 2310, 'SUCCESS', NULL, TIMESTAMP(@d0 - INTERVAL 5 DAY, '20:10:07')),
    (NULL, 'ANALYZE_WRONG', 'deepseek-flash', 'analyze_wrong_v1', 426, 233, 2185, 'SUCCESS', NULL, TIMESTAMP(@d0 - INTERVAL 4 DAY, '22:00:09')),
    (2,    'GEN_QUESTION',  'deepseek-flash', 'gen_question_v1',  520, 980, 6120, 'FAILED',  '输出不合格：第 2 道单选题的答案不在选项里', TIMESTAMP(@d0 - INTERVAL 1 DAY, '10:20:00')),
    (2,    'GEN_QUESTION',  'deepseek-flash', 'gen_question_v1',  520, 1012, 6480, 'SUCCESS', NULL, TIMESTAMP(@d0 - INTERVAL 1 DAY, '10:20:30')),
    (4,    'ANALYZE_WRONG', 'deepseek-flash', 'analyze_wrong_v1', 431, 240, 2250, 'SUCCESS', NULL, TIMESTAMP(@d0, '08:05:00'));
