-- 已有的 adaptive_practice 库升级到 M6：只加专项练习记录表，不动已有数据。
-- 新建库直接执行 schema.sql 即可，不需要这个文件。
--   mysql -uroot -p < sql/upgrade-m6.sql

SET NAMES utf8mb4;

USE adaptive_practice;

-- 专项练习记录（M6）：学生在掌握度页对一个知识点发起的自测，每答一题写一条；计入掌握度，答错的题进错题本
CREATE TABLE IF NOT EXISTS drill_record (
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
