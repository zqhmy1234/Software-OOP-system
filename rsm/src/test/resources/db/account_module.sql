-- 同学b 模块的测试前置：确保 rsm_user_wechat 表存在并清空。
-- 与 mysql_init/03_user_wechat.sql 结构一致（测试库 rsm_mvp_test 用）。

CREATE TABLE IF NOT EXISTS `rsm_user_wechat`
(
    `id`          bigint       NOT NULL AUTO_INCREMENT,
    `user_id`     bigint       NOT NULL,
    `open_id`     varchar(128) NOT NULL,
    `create_time` datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_open_id` (`open_id`),
    UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

DELETE FROM `rsm_user_wechat`;
