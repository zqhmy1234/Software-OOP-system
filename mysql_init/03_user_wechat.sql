-- =====================================================================
-- 同学b · 用户账户与权限数据 —— 增补建表脚本
-- 用法：mysql -u root -p --default-character-set=utf8mb4 < mysql_init/03_user_wechat.sql
-- 在 01_schema.sql 之后执行；只新增表，不修改 MVP 已有表结构。
-- =====================================================================

USE `rsm_mvp`;

-- 微信小程序账号绑定：一个 openId 对应一个员工账号，一个员工账号只绑一个微信
CREATE TABLE IF NOT EXISTS `rsm_user_wechat`
(
    `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '绑定id',
    `user_id`     bigint       NOT NULL COMMENT '员工账号id（rsm_user.id）',
    `open_id`     varchar(128) NOT NULL COMMENT '微信 openId（code2Session 返回）',
    `create_time` datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
    `update_time` datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_open_id` (`open_id`),
    UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='微信小程序账号绑定表';
