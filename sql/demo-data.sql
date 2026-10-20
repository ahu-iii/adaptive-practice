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
