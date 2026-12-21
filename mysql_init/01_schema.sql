-- =====================================================================
-- RSM MVP 建表脚本
-- 库：rsm_mvp    字符集：utf8mb4
--
-- 设计来源：
--   1) 表名与字段命名沿用 reference/RSM_System（rsm_* 前缀、下划线命名、审计字段）；
--   2) 结构以 RSM-Ruoyi-main/sql/rsm3.0.sql（完整设计）为蓝本裁剪；
--   3) 按 MVP 的 6 条 backlog 补齐参考库撑不起的部分：隐患五态、处理记录、
--      巡检项图片、作业风险等级。
--
-- 状态码（与 rsm3.0.sql 保持一致，便于日后合并）：
--   rsm_task.approval_status            0 待审批  1 通过  2 驳回
--   rsm_patrol_list.status              0 未完成  1 已完成  2 已过期
--   rsm_patrol_item.status              0 未检查  2 未发现隐患  3 发现隐患
--   rsm_unverified_risk.status          0 待查    2 未发现隐患  3 发现隐患
--   rsm_hidden_trouble.status           0 待审核  1 待指派  2 整改中  3 待复查  4 已闭环
--   rsm_hidden_trouble.close_type       1 整改闭环  2 误报关闭
--   rsm_snapshot.status / property      0 待审核/1 已定性 ；0 隐患/1 非隐患
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `rsm_mvp`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_general_ci;

USE `rsm_mvp`;

-- ---------------------------------------------------------------------
-- 用户（MVP 只保留 4 个固定角色，不建 sys_menu / sys_role）
-- role_code: ADMIN 管理员 / SUPERVISOR 隐患主管 / SAFETY 安全员 / WORKER 现场员工
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_user`;
CREATE TABLE `rsm_user`
(
    `id`          bigint      NOT NULL AUTO_INCREMENT COMMENT '用户id',
    `username`    varchar(64) NOT NULL COMMENT '登录账号',
    `password`    varchar(100) NOT NULL COMMENT 'BCrypt 密文',
    `nick_name`   varchar(64)  DEFAULT NULL COMMENT '姓名',
    `phone`       varchar(15)  DEFAULT NULL COMMENT '手机号',
    `role_code`   varchar(20) NOT NULL COMMENT 'ADMIN/SUPERVISOR/SAFETY/WORKER',
    `status`      tinyint      DEFAULT 0 COMMENT '0正常 1停用',
    `create_time` datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

-- ---------------------------------------------------------------------
-- 风险库：作业必须从这里选风险，风险等级决定是否审批
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_risk`;
CREATE TABLE `rsm_risk`
(
    `id`               bigint NOT NULL AUTO_INCREMENT COMMENT '风险id',
    `risk_name`        varchar(150)  DEFAULT '' COMMENT '风险名称',
    `risk_type`        varchar(20)   DEFAULT NULL COMMENT '作业风险/生产现场风险/设备风险/其他',
    `supervisor`       varchar(150)  DEFAULT NULL COMMENT '监管人',
    `control_standard` text COMMENT '管控标准',
    `position`         varchar(150)  DEFAULT '' COMMENT '风险位置名',
    `risk_level`       char(1)       DEFAULT NULL COMMENT '风险等级 A/B/C/D',
    `risk_info`        varchar(150)  DEFAULT '' COMMENT '风险信息',
    `risk_describe`    varchar(500)  DEFAULT '' COMMENT '风险描述',
    `risk_conseq`      text COMMENT '风险后果',
    `control_measure`  text COMMENT '管控措施',
    `remark`           varchar(500)  DEFAULT NULL,
    `status`           tinyint       DEFAULT 0 COMMENT '0启用 1停用',
    `del_flag`         tinyint       DEFAULT 0 COMMENT '0存在 1删除',
    `create_by`        varchar(64)   DEFAULT NULL,
    `create_time`      datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_by`        varchar(64)   DEFAULT NULL,
    `update_time`      datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_risk_level` (`risk_level`),
    KEY `idx_risk_name` (`risk_name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='风险库表';

-- ---------------------------------------------------------------------
-- 巡查点：挂在风险下；qr_code 是扫码入口
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_patrol_point`;
CREATE TABLE `rsm_patrol_point`
(
    `id`                bigint      NOT NULL AUTO_INCREMENT COMMENT '巡查点id',
    `patrol_name`       varchar(64) NOT NULL COMMENT '巡查点名称',
    `patrol_desc`       varchar(255)  DEFAULT NULL COMMENT '巡查点描述',
    `position`          varchar(150)  DEFAULT '' COMMENT '位置名',
    `location_describe` varchar(255)  DEFAULT NULL COMMENT '位置说明',
    `security_officer`  varchar(30)   DEFAULT NULL COMMENT '安全员',
    `risk_id`           bigint        DEFAULT NULL COMMENT '所属风险id（生成清单用）',
    `check_item`        varchar(255)  DEFAULT NULL COMMENT '默认检查项',
    `qr_code`           varchar(64)   DEFAULT NULL COMMENT '二维码内容编码',
    `last_patrol_time`  datetime      DEFAULT NULL COMMENT '最近一次巡查时间',
    `patrol_frequency`  int           DEFAULT 0 COMMENT '巡查次数',
    `status`            tinyint       DEFAULT 0 COMMENT '0正常 1停用',
    `del_flag`          tinyint       DEFAULT 0 COMMENT '0存在 1删除',
    `create_by`         varchar(30)   DEFAULT NULL,
    `create_time`       datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_by`         varchar(30)   DEFAULT NULL,
    `update_time`       datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `remark`            varchar(255)  DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_qr` (`qr_code`),
    KEY `idx_points_risk` (`risk_id`, `status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='巡查点表';

-- ---------------------------------------------------------------------
-- 作业计划：risk_id 必填，risk_level 从风险库复制
-- A 级走审批，B/C/D 创建即自动通过
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_task`;
CREATE TABLE `rsm_task`
(
    `id`             bigint      NOT NULL AUTO_INCREMENT COMMENT '作业id',
    `task_name`      varchar(100) NOT NULL DEFAULT '' COMMENT '作业名称',
    `type_name`      varchar(100)  DEFAULT NULL COMMENT '类型名称',
    `dept_name`      varchar(100)  DEFAULT NULL COMMENT '班组名称',
    `start_time`     datetime      DEFAULT NULL COMMENT '作业开始时间',
    `end_time`       datetime      DEFAULT NULL COMMENT '作业结束时间',
    `task_date`      date          DEFAULT NULL COMMENT '作业日（生成清单的日期维度）',
    `risk_id`        bigint      NOT NULL COMMENT '风险关联id（必填）',
    `risk_level`     char(1)       DEFAULT NULL COMMENT '风险等级 A/B/C/D',
    `mandate_holder` varchar(64)   DEFAULT NULL COMMENT '负责人',
    `approval_status` tinyint      DEFAULT 0 COMMENT '0待审批 1通过 2驳回',
    `reviewer_id`    bigint        DEFAULT NULL COMMENT '审批人id',
    `reviewer`       varchar(64)   DEFAULT NULL COMMENT '审批人姓名',
    `review_time`    datetime      DEFAULT NULL COMMENT '审批时间',
    `review_opinion` varchar(500)  DEFAULT NULL COMMENT '审批意见',
    `task_desc`      varchar(500)  DEFAULT NULL COMMENT '作业描述',
    `position_info`  varchar(500)  DEFAULT NULL COMMENT '作业位置',
    `generated_time` datetime      DEFAULT NULL COMMENT '清单生成时间',
    `create_by`      varchar(64)   DEFAULT NULL COMMENT '创建人账号',
    `remark`         varchar(500)  DEFAULT NULL,
    `create_time`    datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_by`      varchar(64)   DEFAULT NULL,
    `update_time`    datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_task_date` (`task_date`),
    KEY `idx_task_risk` (`risk_id`),
    KEY `idx_task_status` (`approval_status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='作业表';

-- ---------------------------------------------------------------------
-- 待查项：作业审批通过后，按"风险下的启用巡查点"逐点生成
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_unverified_risk`;
CREATE TABLE `rsm_unverified_risk`
(
    `id`                 bigint      NOT NULL AUTO_INCREMENT COMMENT '待查项id',
    `unverified_risk_name` varchar(150) DEFAULT '' COMMENT '待查项名称（风险名-点位名）',
    `task_id`            bigint        DEFAULT NULL COMMENT '作业id',
    `risk_id`            bigint      NOT NULL COMMENT '关联风险id',
    `patrol_point_id`    bigint        DEFAULT NULL COMMENT '关联巡查点id',
    `patrol_list_id`     bigint        DEFAULT NULL COMMENT '所属巡查清单id',
    `risk_type`          varchar(20)   DEFAULT NULL COMMENT '类型',
    `admin`              varchar(150)  DEFAULT NULL COMMENT '管理员',
    `control_standard`   text COMMENT '巡查标准',
    `position`           varchar(150)  DEFAULT '' COMMENT '位置',
    `check_item`         varchar(255)  DEFAULT NULL COMMENT '检查项',
    `status`             tinyint       DEFAULT 0 COMMENT '0待查 2未发现隐患 3发现隐患',
    `handler_img`        text COMMENT '检查图片',
    `handler_desc`       varchar(255)  DEFAULT NULL COMMENT '检查描述',
    `photo_meta`         text COMMENT '照片元数据 JSON（时间/经纬度/操作人）',
    `check_time`         datetime      DEFAULT NULL COMMENT '检查时间',
    `remark`             varchar(255)  DEFAULT NULL,
    `create_by`          varchar(64)   DEFAULT NULL,
    `create_time`        datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_by`          varchar(64)   DEFAULT NULL,
    `update_time`        datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_point` (`task_id`, `patrol_point_id`),
    KEY `idx_unverified_list` (`patrol_list_id`),
    KEY `idx_unverified_risk` (`risk_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='风险待查项表';

-- ---------------------------------------------------------------------
-- 巡查清单：每个作业每个作业日一条
-- uk_task_date 是"重复生成不重复建单"的兜底
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_patrol_list`;
CREATE TABLE `rsm_patrol_list`
(
    `id`                  bigint      NOT NULL AUTO_INCREMENT COMMENT '清单id',
    `patrol_list_name`    varchar(64) NOT NULL COMMENT '巡查清单名称',
    `patrol_list_desc`    varchar(255)  DEFAULT NULL COMMENT '巡查清单描述',
    `task_id`             bigint        DEFAULT NULL COMMENT '作业id',
    `classify`            tinyint       DEFAULT NULL COMMENT '0安全巡查 1岗位巡查 2位置',
    `principal_id`        bigint        DEFAULT NULL COMMENT '负责人id',
    `principal_name`      varchar(64)   DEFAULT NULL COMMENT '负责人姓名',
    `list_date`           date          DEFAULT NULL COMMENT '巡查日期',
    `start_time`          datetime      DEFAULT NULL COMMENT '开始时间',
    `end_time`            datetime      DEFAULT NULL COMMENT '结束时间',
    `deadline`            datetime      DEFAULT NULL COMMENT '截止时间（过期判断）',
    `checked_count`       int           DEFAULT 0 COMMENT '已检查数量',
    `hidden_trouble_count` int          DEFAULT 0 COMMENT '发现隐患数量',
    `finish_time`         datetime      DEFAULT NULL COMMENT '完成时间',
    `status`              tinyint       DEFAULT 0 COMMENT '0未完成 1已完成 2已过期',
    `late_flag`           tinyint       DEFAULT 0 COMMENT '1表示过期后才完成',
    `del_flag`            tinyint       DEFAULT 0 COMMENT '0存在 1删除',
    `create_by`           varchar(30)   DEFAULT NULL,
    `create_time`         datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_by`           varchar(30)   DEFAULT NULL,
    `update_time`         datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `remark`              varchar(255)  DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_date` (`task_id`, `list_date`),
    KEY `idx_list_date_status` (`list_date`, `status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='巡查清单表';

-- ---------------------------------------------------------------------
-- 巡检项：每项必须拍照才能提交（BL-03）
-- client_submit_id 是弱网重复同步的幂等键
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_patrol_item`;
CREATE TABLE `rsm_patrol_item`
(
    `id`                bigint NOT NULL AUTO_INCREMENT COMMENT '巡检项id',
    `patrol_list_id`    bigint NOT NULL COMMENT '巡查清单id',
    `patrol_point_id`   bigint NOT NULL COMMENT '巡查点id',
    `unverified_risk_id` bigint   DEFAULT NULL COMMENT '待查项id',
    `check_item`        varchar(255)  DEFAULT NULL COMMENT '检测项',
    `status`            tinyint NOT NULL DEFAULT 0 COMMENT '0未检查 2未发现隐患 3发现隐患',
    `handler_img`       text COMMENT '带水印的检查照片',
    `handler_desc`      varchar(255)  DEFAULT NULL COMMENT '检查描述/隐患描述',
    `photo_meta`        text COMMENT '照片元数据 JSON',
    `handler_id`        bigint        DEFAULT NULL COMMENT '检查人id',
    `handler_name`      varchar(64)   DEFAULT NULL COMMENT '检查人姓名',
    `check_time`        datetime      DEFAULT NULL COMMENT '检查时间',
    `hidden_trouble_id` bigint        DEFAULT NULL COMMENT '发现隐患时生成的隐患id',
    `client_submit_id`  varchar(64)   DEFAULT NULL COMMENT '离线提交幂等键',
    `create_time`       datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_time`       datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `remark`            varchar(255)  DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_list_point` (`patrol_list_id`, `patrol_point_id`),
    KEY `idx_item_list_status` (`patrol_list_id`, `status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='巡检项表';

-- ---------------------------------------------------------------------
-- 隐患：五态闭环（BL-04）
-- 0待审核 → 1待指派 → 2整改中 → 3待复查 → 4已闭环
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_hidden_trouble`;
CREATE TABLE `rsm_hidden_trouble`
(
    `id`                bigint      NOT NULL AUTO_INCREMENT COMMENT '隐患id',
    `trouble_title`     varchar(64) NOT NULL COMMENT '隐患标题',
    `creator_id`        bigint      NOT NULL COMMENT '创建人id',
    `creator_name`      varchar(64)   DEFAULT NULL COMMENT '创建人姓名',
    `phone`             varchar(15)   DEFAULT NULL COMMENT '联系方式',
    `trouble_img_path`  text COMMENT '隐患图片路径（逗号分隔）',
    `trouble_desc`      varchar(255)  DEFAULT NULL COMMENT '隐患描述',
    `status`            tinyint     NOT NULL DEFAULT 0 COMMENT '0待审核 1待指派 2整改中 3待复查 4已闭环',
    `trouble_classify`  int           DEFAULT 0 COMMENT '0地质 1设备 2环境 3生产 4其他',
    `risk_level`        char(1)       DEFAULT NULL COMMENT '隐患等级 A/B/C/D',
    `source`            tinyint     NOT NULL DEFAULT 0 COMMENT '0巡查 1随手拍 2人工',
    `relation_id`       bigint        DEFAULT NULL COMMENT '关联id（巡检项id / 随手拍id）',
    `location`          varchar(255)  DEFAULT NULL COMMENT '位置描述',
    `longitude`         decimal(10, 6) DEFAULT NULL COMMENT '经度',
    `latitude`          decimal(10, 6) DEFAULT NULL COMMENT '纬度',
    `photo_meta`        text COMMENT '照片元数据 JSON',
    `auditor`           varchar(64)   DEFAULT NULL COMMENT '审核人',
    `audit_time`        datetime      DEFAULT NULL COMMENT '审核时间',
    `audit_opinion`     varchar(255)  DEFAULT NULL COMMENT '审核意见',
    `handler_id`        bigint        DEFAULT NULL COMMENT '整改人id',
    `handler_name`      varchar(64)   DEFAULT NULL COMMENT '整改人姓名',
    `handle_img_path`   text COMMENT '整改图片',
    `rectify_desc`      varchar(256)  DEFAULT NULL COMMENT '整改描述',
    `rectify_time`      datetime      DEFAULT NULL COMMENT '整改时间',
    `deadline`          datetime      DEFAULT NULL COMMENT '整改期限（超期标红）',
    `reviewer`          varchar(64)   DEFAULT NULL COMMENT '复查人',
    `review_time`       datetime      DEFAULT NULL COMMENT '复查时间',
    `review_opinion`    varchar(255)  DEFAULT NULL COMMENT '复查意见',
    `close_type`        tinyint       DEFAULT NULL COMMENT '1整改闭环 2误报关闭',
    `close_time`        datetime      DEFAULT NULL COMMENT '闭环时间',
    `create_time`       datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_time`       datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `remark`            varchar(255)  DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_trouble_status` (`status`),
    KEY `idx_trouble_deadline` (`status`, `deadline`),
    KEY `idx_trouble_source` (`source`, `relation_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='隐患表';

-- ---------------------------------------------------------------------
-- 隐患处理记录：每次状态迁移留一条，构成台账时间线
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_hidden_trouble_record`;
CREATE TABLE `rsm_hidden_trouble_record`
(
    `id`            bigint NOT NULL AUTO_INCREMENT COMMENT '记录id',
    `trouble_id`    bigint NOT NULL COMMENT '隐患id',
    `action`        varchar(20) NOT NULL COMMENT 'REPORT/AUDIT/ASSIGN/RECTIFY/REVIEW/CLOSE',
    `from_status`   tinyint      DEFAULT NULL COMMENT '迁移前状态',
    `to_status`     tinyint      DEFAULT NULL COMMENT '迁移后状态',
    `operator_id`   bigint       DEFAULT NULL COMMENT '操作人id',
    `operator_name` varchar(64)  DEFAULT NULL COMMENT '操作人姓名',
    `opinion`       varchar(255) DEFAULT NULL COMMENT '意见',
    `img_path`      text COMMENT '本条记录的图片',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_record_trouble` (`trouble_id`, `create_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='隐患处理记录表';

-- ---------------------------------------------------------------------
-- 随手拍：拍照 + 定位 + 一句话即可提交（BL-05）
-- 审核定性为隐患时生成隐患并回填 trouble_id
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `rsm_snapshot`;
CREATE TABLE `rsm_snapshot`
(
    `id`               bigint      NOT NULL AUTO_INCREMENT COMMENT '随手拍id',
    `question_title`   varchar(64) NOT NULL COMMENT '问题标题',
    `question_desc`    varchar(255)  DEFAULT NULL COMMENT '问题描述',
    `creator_name`     varchar(30)   DEFAULT NULL COMMENT '上传人姓名',
    `creator_id`       bigint      NOT NULL COMMENT '上传人id',
    `phone`            varchar(15)   DEFAULT NULL COMMENT '联系方式',
    `img_path`         text COMMENT '图片路径',
    `location`         varchar(255)  DEFAULT NULL COMMENT '位置描述',
    `longitude`        decimal(10, 6) DEFAULT NULL,
    `latitude`         decimal(10, 6) DEFAULT NULL,
    `photo_meta`       text COMMENT '照片元数据 JSON',
    `status`           tinyint       DEFAULT 0 COMMENT '0待审核 1已定性',
    `handler`          varchar(30)   DEFAULT NULL COMMENT '审批人',
    `handler_img_path` text COMMENT '处理后的现场图片',
    `approval_reply`   varchar(255)  DEFAULT NULL COMMENT '审批回复',
    `property`         tinyint       DEFAULT NULL COMMENT '0隐患 1非隐患',
    `trouble_id`       bigint        DEFAULT NULL COMMENT '定性为隐患后生成的隐患id',
    `handler_time`     datetime      DEFAULT NULL COMMENT '处理时间',
    `create_time`      datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_time`      datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `remark`           varchar(255)  DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_snapshot_status` (`status`, `create_time`),
    KEY `idx_snapshot_creator` (`creator_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='随手拍问题表';
