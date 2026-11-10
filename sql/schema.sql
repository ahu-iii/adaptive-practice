-- 错因驱动的自适应练习与复习系统：建表脚本（MySQL 8，utf8mb4）
-- 用法：mysql -uroot -p < sql/schema.sql
-- 注意：会删除并重建 adaptive_practice 库。

-- 不依赖 mysql 客户端的默认字符集（有的机器默认 latin1，会把中文存成乱码）
SET NAMES utf8mb4;

DROP DATABASE IF EXISTS adaptive_practice;
CREATE DATABASE adaptive_practice DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE adaptive_practice;

-- 用户
CREATE TABLE `user` (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt',
    real_name     VARCHAR(50)  NOT NULL,
    role          ENUM ('ADMIN','TEACHER','STUDENT') NOT NULL,
    status        ENUM ('ACTIVE','DISABLED')         NOT NULL DEFAULT 'ACTIVE',
    must_change_password TINYINT(1) NOT NULL DEFAULT 0 COMMENT '还在用初始密码（新建或被重置），登录后必须先改',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB COMMENT '用户';

-- 课程
CREATE TABLE course (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500) NULL,
    teacher_id  BIGINT       NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_course_teacher (teacher_id),
    CONSTRAINT fk_course_teacher FOREIGN KEY (teacher_id) REFERENCES `user` (id)
) ENGINE = InnoDB COMMENT '课程';

-- 选课关系
CREATE TABLE course_student (
    course_id  BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    PRIMARY KEY (course_id, student_id),
    KEY idx_cs_student (student_id),
    CONSTRAINT fk_cs_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_cs_student FOREIGN KEY (student_id) REFERENCES `user` (id)
) ENGINE = InnoDB COMMENT '选课关系';

-- 知识点（两级树）
CREATE TABLE knowledge_point (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    course_id BIGINT       NOT NULL,
    parent_id BIGINT       NULL COMMENT '为空表示一级知识点',
    name      VARCHAR(100) NOT NULL,
    sort      INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_kp_course (course_id, parent_id, sort),
    CONSTRAINT fk_kp_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_kp_parent FOREIGN KEY (parent_id) REFERENCES knowledge_point (id)
) ENGINE = InnoDB COMMENT '知识点';

-- 题目
CREATE TABLE question (
    id           BIGINT   NOT NULL AUTO_INCREMENT,
    course_id    BIGINT   NOT NULL,
    kp_id        BIGINT   NOT NULL,
    type         ENUM ('SINGLE','MULTIPLE','JUDGE','BLANK','SHORT') NOT NULL COMMENT '单选/多选/判断/填空/简答',
    stem         TEXT     NOT NULL,
    options_json JSON     NULL COMMENT '选择题选项，例如 [{"key":"A","text":"..."}]',
    answer       TEXT     NOT NULL COMMENT '单选 A；多选 A,C；判断 T/F；填空 JSON 数组（每空可多个可接受答案）；简答为参考答案',
    analysis     TEXT     NULL,
    difficulty   TINYINT  NOT NULL DEFAULT 2 COMMENT '1 易 / 2 中 / 3 难',
    status       ENUM ('PENDING_REVIEW','ENABLED','REJECTED','DISABLED') NOT NULL DEFAULT 'ENABLED',
    source       ENUM ('MANUAL','IMPORT','AI') NOT NULL DEFAULT 'MANUAL',
    created_by   BIGINT   NOT NULL,
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_question_filter (course_id, kp_id, status),
    CONSTRAINT fk_question_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_question_kp FOREIGN KEY (kp_id) REFERENCES knowledge_point (id),
    CONSTRAINT fk_question_creator FOREIGN KEY (created_by) REFERENCES `user` (id),
    CONSTRAINT ck_question_difficulty CHECK (difficulty BETWEEN 1 AND 3)
) ENGINE = InnoDB COMMENT '题目';

-- 练习
CREATE TABLE practice (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    course_id    BIGINT       NOT NULL,
    title        VARCHAR(200) NOT NULL,
    start_at     DATETIME     NOT NULL,
    end_at       DATETIME     NOT NULL,
    status       ENUM ('DRAFT','PUBLISHED','CLOSED','SCORED') NOT NULL DEFAULT 'DRAFT',
    created_by   BIGINT       NOT NULL,
    published_at DATETIME     NULL,
    PRIMARY KEY (id),
    KEY idx_practice_course (course_id, status),
    KEY idx_practice_due (status, end_at),
    CONSTRAINT fk_practice_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_practice_creator FOREIGN KEY (created_by) REFERENCES `user` (id)
) ENGINE = InnoDB COMMENT '练习';

-- 练习题目（发布时写入快照，之后改题不影响已发布练习）
CREATE TABLE practice_question (
    practice_id   BIGINT       NOT NULL,
    seq           INT          NOT NULL,
    question_id   BIGINT       NOT NULL,
    score         DECIMAL(5,1) NOT NULL,
    snapshot_json JSON         NULL COMMENT '发布时复制的题干、选项、答案、分值',
    PRIMARY KEY (practice_id, seq),
    UNIQUE KEY uk_pq_question (practice_id, question_id),
    KEY idx_pq_question (question_id),
    CONSTRAINT fk_pq_practice FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT fk_pq_question FOREIGN KEY (question_id) REFERENCES question (id)
) ENGINE = InnoDB COMMENT '练习题目';

-- 作答记录
CREATE TABLE submission (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    practice_id      BIGINT       NOT NULL,
    student_id       BIGINT       NOT NULL,
    status           ENUM ('IN_PROGRESS','SUBMITTED','PENDING_REVIEW','GRADED') NOT NULL DEFAULT 'IN_PROGRESS',
    started_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submitted_at     DATETIME     NULL,
    auto_submitted   TINYINT(1)   NOT NULL DEFAULT 0,
    objective_score  DECIMAL(6,1) NULL,
    subjective_score DECIMAL(6,1) NULL,
    total_score      DECIMAL(6,1) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_submission (practice_id, student_id),
    KEY idx_submission_student (student_id),
    CONSTRAINT fk_submission_practice FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT fk_submission_student FOREIGN KEY (student_id) REFERENCES `user` (id)
) ENGINE = InnoDB COMMENT '作答记录';

-- 每题答案
CREATE TABLE answer_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    submission_id BIGINT       NOT NULL,
    question_id   BIGINT       NOT NULL,
    answer        TEXT         NULL,
    is_correct    TINYINT(1)   NULL,
    score         DECIMAL(5,1) NULL COMMENT '客观题自动判分',
    ai_status     ENUM ('NONE','PENDING','DONE','FAILED') NOT NULL DEFAULT 'NONE',
    ai_score      DECIMAL(5,1) NULL COMMENT 'AI 建议分（仅简答题）',
    ai_comment    TEXT         NULL,
    final_score   DECIMAL(5,1) NULL,
    reviewed_by   BIGINT       NULL,
    reviewed_at   DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_answer (submission_id, question_id),
    KEY idx_answer_ai (ai_status),
    CONSTRAINT fk_answer_submission FOREIGN KEY (submission_id) REFERENCES submission (id),
    CONSTRAINT fk_answer_question FOREIGN KEY (question_id) REFERENCES question (id),
    CONSTRAINT fk_answer_reviewer FOREIGN KEY (reviewed_by) REFERENCES `user` (id)
) ENGINE = InnoDB COMMENT '每题答案';

-- 错题本
CREATE TABLE wrong_item (
    id             BIGINT     NOT NULL AUTO_INCREMENT,
    student_id     BIGINT     NOT NULL,
    question_id    BIGINT     NOT NULL,
    course_id      BIGINT     NOT NULL,
    wrong_count    INT        NOT NULL DEFAULT 1,
    status         ENUM ('REVIEWING','MASTERED') NOT NULL DEFAULT 'REVIEWING',
    review_stage   TINYINT    NOT NULL DEFAULT 1 COMMENT '1..5，对应间隔 1/2/4/7/15 天',
    correct_streak TINYINT    NOT NULL DEFAULT 0,
    next_review_at DATETIME   NULL,
    last_wrong_at  DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ai_status      ENUM ('NONE','PENDING','DONE','FAILED') NOT NULL DEFAULT 'NONE',
    ai_error_type  ENUM ('CONCEPT','READING','CALCULATION','MEMORY','CARELESS') NULL
        COMMENT '概念不清/审题错误/计算错误/记忆错误/粗心',
    ai_analysis    TEXT       NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wrong_item (student_id, question_id),
    KEY idx_wrong_review (student_id, next_review_at),
    KEY idx_wrong_course (course_id),
    CONSTRAINT fk_wrong_student FOREIGN KEY (student_id) REFERENCES `user` (id),
    CONSTRAINT fk_wrong_question FOREIGN KEY (question_id) REFERENCES question (id),
    CONSTRAINT fk_wrong_course FOREIGN KEY (course_id) REFERENCES course (id)
) ENGINE = InnoDB COMMENT '错题本';

-- 复习记录
CREATE TABLE review_log (
    id            BIGINT     NOT NULL AUTO_INCREMENT,
    wrong_item_id BIGINT     NOT NULL,
    answer        TEXT       NULL,
    is_correct    TINYINT(1) NOT NULL,
    created_at    DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_review_item (wrong_item_id, created_at),
    CONSTRAINT fk_review_item FOREIGN KEY (wrong_item_id) REFERENCES wrong_item (id)
) ENGINE = InnoDB COMMENT '复习记录';

-- 专项练习记录（M6）：学生在掌握度页对一个知识点发起的自测，每答一题写一条；计入掌握度，答错的题进错题本
CREATE TABLE drill_record (
    id          BIGINT     NOT NULL AUTO_INCREMENT,
    student_id  BIGINT     NOT NULL,
    course_id   BIGINT     NOT NULL,
    kp_id       BIGINT     NOT NULL COMMENT '发起专项练习的知识点（可能是一级知识点，题目挂在它的子知识点上）',
    question_id BIGINT     NOT NULL,
    answer      TEXT       NULL COMMENT '“不会，看答案”时为空',
    is_correct  TINYINT(1) NOT NULL,
    created_at  DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_drill_student (student_id, course_id, created_at),
    CONSTRAINT fk_drill_student FOREIGN KEY (student_id) REFERENCES `user` (id),
    CONSTRAINT fk_drill_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_drill_kp FOREIGN KEY (kp_id) REFERENCES knowledge_point (id),
    CONSTRAINT fk_drill_question FOREIGN KEY (question_id) REFERENCES question (id)
) ENGINE = InnoDB COMMENT '专项练习记录';

-- AI 调用日志（额度计数 + 成本统计）
CREATE TABLE ai_call_log (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    user_id        BIGINT       NULL COMMENT '系统触发的调用为空',
    feature        ENUM ('GEN_QUESTION','GRADE_SHORT','ANALYZE_WRONG','EXPLAIN','VARIANT') NOT NULL,
    model          VARCHAR(100) NOT NULL,
    prompt_version VARCHAR(50)  NOT NULL,
    input_tokens   INT          NULL,
    output_tokens  INT          NULL,
    latency_ms     INT          NULL,
    status         ENUM ('SUCCESS','FAILED') NOT NULL,
    error_msg      VARCHAR(1000) NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ai_quota (user_id, created_at),
    KEY idx_ai_feature (feature, created_at),
    CONSTRAINT fk_ai_user FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE = InnoDB COMMENT 'AI 调用日志';
