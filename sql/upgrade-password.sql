-- 已有的 adaptive_practice 库升级：用户表加“登录后必须先改密码”标记，不动已有数据。
-- 新建库直接执行 schema.sql 即可，不需要这个文件。重复执行会报“列已存在”，可以忽略。
--   mysql -uroot -p < sql/upgrade-password.sql
-- 已有账号默认为 0（不强制）：演示账号要保持 123456 方便演示；
-- 想让某些已有账号下次登录时改密码，在“用户管理”里点一次“重置密码”。

SET NAMES utf8mb4;

USE adaptive_practice;

ALTER TABLE `user`
    ADD COLUMN must_change_password TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '还在用初始密码（新建或被重置），登录后必须先改' AFTER status;
