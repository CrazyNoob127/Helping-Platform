-- ============================================================
-- 搭把手 · 互帮互助平台  数据库结构与建库脚本
-- MySQL 8.0 / utf8mb4
-- 执行方式：mysql -uroot -p < schema.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS `helpinghand`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE `helpinghand`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `sys_message`;
DROP TABLE IF EXISTS `user_evaluation`;
DROP TABLE IF EXISTS `match_record_item`;
DROP TABLE IF EXISTS `match_record`;
DROP TABLE IF EXISTS `task_order`;
DROP TABLE IF EXISTS `reward_task`;
DROP TABLE IF EXISTS `user_skill`;
DROP TABLE IF EXISTS `sys_category`;
DROP TABLE IF EXISTS `sys_user`;

-- ------------------------------------------------------------
-- 1. 用户表
-- ------------------------------------------------------------
CREATE TABLE `sys_user` (
  `id`              VARCHAR(32)  NOT NULL COMMENT '用户编号，如 U2026001',
  `account`         VARCHAR(50)  NOT NULL COMMENT '登录账号',
  `password`        VARCHAR(100) NOT NULL COMMENT '演示密码（明文）',
  `name`            VARCHAR(50)  NOT NULL COMMENT '昵称',
  `avatar`          VARCHAR(8)   DEFAULT NULL COMMENT '头像文字',
  `phone`           VARCHAR(30)  DEFAULT NULL COMMENT '手机号（脱敏展示）',
  `community`       VARCHAR(50)  DEFAULT NULL COMMENT '所在社区',
  `role`            VARCHAR(20)  DEFAULT '普通用户' COMMENT '普通用户/互助达人/管理员',
  `rating`          DECIMAL(3,1) DEFAULT 5.0 COMMENT '评分 0-5',
  `helped_count`    INT          DEFAULT 0 COMMENT '帮助次数',
  `published_count` INT          DEFAULT 0 COMMENT '发布次数',
  `status`          VARCHAR(20)  DEFAULT '正常' COMMENT '正常/冻结/待审核',
  `intro`           VARCHAR(255) DEFAULT NULL COMMENT '个人简介',
  `lang_tags`     VARCHAR(255) DEFAULT NULL COMMENT '常用沟通语言标签（个人偏好，用户自由填写），逗号分隔',
  `join_date`       DATE         DEFAULT NULL COMMENT '加入日期',
  `main_category`   VARCHAR(20)  DEFAULT NULL COMMENT '擅长分类',
  `distance_km`     DECIMAL(4,2) DEFAULT 1.00 COMMENT '模拟距离（公里）',
  `idle_status`     VARCHAR(10)  DEFAULT '空闲' COMMENT '空闲/忙碌',
  `completed_rate`  INT          DEFAULT 95 COMMENT '历史完成率（%）',
  `response_time`   VARCHAR(30)  DEFAULT '平均 10 分钟响应',
  `create_time`     DATETIME     DEFAULT NULL,
  `update_time`     DATETIME     DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_account` (`account`),
  KEY `idx_user_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户信息';

-- ------------------------------------------------------------
-- 2. 用户技能标签
-- ------------------------------------------------------------
CREATE TABLE `user_skill` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `user_id`    VARCHAR(32) NOT NULL,
  `skill_name` VARCHAR(50) NOT NULL,
  `sort_no`    INT         DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_skill_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户技能标签';

-- ------------------------------------------------------------
-- 3. 任务分类
-- ------------------------------------------------------------
CREATE TABLE `sys_category` (
  `id`          INT         NOT NULL AUTO_INCREMENT,
  `name`        VARCHAR(50) NOT NULL,
  `icon`        VARCHAR(50) DEFAULT NULL,
  `color`       VARCHAR(20) DEFAULT NULL,
  `bg`          VARCHAR(20) DEFAULT NULL,
  `sort_no`     INT         DEFAULT 0,
  `description` VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务分类';

-- ------------------------------------------------------------
-- 4. 悬赏任务
-- ------------------------------------------------------------
CREATE TABLE `reward_task` (
  `id`           VARCHAR(32)   NOT NULL COMMENT '任务编号，如 DS2026001',
  `title`        VARCHAR(100)  NOT NULL,
  `category`     VARCHAR(50)   NOT NULL,
  `location`     VARCHAR(100)  DEFAULT NULL COMMENT '任务区域',
  `community`    VARCHAR(50)   DEFAULT NULL COMMENT '所属社区',
  `distance`     VARCHAR(20)   DEFAULT NULL COMMENT '模拟距离，如 0.3 km',
  `reward`       DECIMAL(10,2) DEFAULT 0 COMMENT '悬赏金额',
  `deadline`     VARCHAR(50)   DEFAULT NULL COMMENT '期望完成时间（展示文本）',
  `urgency`      VARCHAR(10)   DEFAULT '普通' COMMENT '普通/紧急',
  `avatar`       VARCHAR(8)    DEFAULT NULL,
  `publisher`    VARCHAR(50)   DEFAULT NULL COMMENT '发布者昵称',
  `publisher_id` VARCHAR(32)   DEFAULT NULL,
  `description`  TEXT,
  `tags`         VARCHAR(255)  DEFAULT NULL COMMENT '技能标签，逗号分隔',
  `lang_tags`    VARCHAR(255)  DEFAULT NULL COMMENT '沟通语言标签（用户自由填写），逗号分隔',
  `created_at`   VARCHAR(20)   DEFAULT NULL COMMENT '发布时间（展示文本）',
  `status`       VARCHAR(20)   DEFAULT '招募中' COMMENT '招募中/进行中/已完成/已关闭',
  `create_time`  DATETIME      DEFAULT NULL,
  `completed_time` DATETIME    DEFAULT NULL,
  `update_time`  DATETIME      DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_task_status` (`status`),
  KEY `idx_task_category` (`category`),
  KEY `idx_task_publisher` (`publisher_id`),
  KEY `idx_task_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='悬赏任务';

-- ------------------------------------------------------------
-- 5. 任务订单
-- ------------------------------------------------------------
CREATE TABLE `task_order` (
  `id`          VARCHAR(32)   NOT NULL COMMENT '订单编号，如 OD2026122001',
  `task_id`     VARCHAR(32)   NOT NULL,
  `task_title`  VARCHAR(100)  DEFAULT NULL,
  `client_id`   VARCHAR(32)   DEFAULT NULL COMMENT '委托方',
  `client`      VARCHAR(50)   DEFAULT NULL,
  `helper_id`   VARCHAR(32)   DEFAULT NULL COMMENT '帮助者',
  `helper`      VARCHAR(50)   DEFAULT NULL,
  `amount`      DECIMAL(10,2) DEFAULT 0,
  `status`      VARCHAR(20)   DEFAULT '进行中' COMMENT '待处理/进行中/已完成/已取消',
  `created_at`  VARCHAR(20)   DEFAULT NULL,
  `finished_at` VARCHAR(20)   DEFAULT NULL,
  `create_time` DATETIME      DEFAULT NULL,
  `update_time` DATETIME      DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_order_task` (`task_id`),
  KEY `idx_order_client` (`client_id`),
  KEY `idx_order_helper` (`helper_id`),
  KEY `idx_order_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务订单';

-- ------------------------------------------------------------
-- 6. 智能匹配记录
-- ------------------------------------------------------------
CREATE TABLE `match_record` (
  `id`          VARCHAR(32) NOT NULL COMMENT '匹配编号，如 MT2026122001',
  `task_id`     VARCHAR(32) DEFAULT NULL,
  `task_title`  VARCHAR(100) DEFAULT NULL,
  `category`    VARCHAR(50) DEFAULT NULL,
  `candidates`  INT         DEFAULT 0 COMMENT '候选人数',
  `best_score`  INT         DEFAULT 0 COMMENT '最高匹配分',
  `result`      VARCHAR(20) DEFAULT '已匹配' COMMENT '已匹配/匹配中/已关闭',
  `created_at`  VARCHAR(20) DEFAULT NULL,
  `create_time` DATETIME    DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_match_task` (`task_id`),
  KEY `idx_match_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='智能匹配记录';

-- ------------------------------------------------------------
-- 7. 匹配候选明细
-- ------------------------------------------------------------
CREATE TABLE `match_record_item` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT,
  `record_id`    VARCHAR(32) NOT NULL,
  `user_id`      VARCHAR(32) DEFAULT NULL,
  `name`         VARCHAR(50) DEFAULT NULL,
  `avatar`       VARCHAR(8)  DEFAULT NULL,
  `score`        INT         DEFAULT 0,
  `distance`     VARCHAR(20) DEFAULT NULL,
  `distance_km`  DECIMAL(4,2) DEFAULT 0,
  `skill_score`  INT         DEFAULT 0,
  `credit_score` INT         DEFAULT 0,
  `reasons`      VARCHAR(255) DEFAULT NULL,
  `sort_no`      INT         DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_item_record` (`record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='匹配候选明细';

-- ------------------------------------------------------------
-- 8. 用户评价
-- ------------------------------------------------------------
CREATE TABLE `user_evaluation` (
  `id`          VARCHAR(32)  NOT NULL COMMENT '评价编号，如 EV2026122001',
  `task_id`     VARCHAR(32)  DEFAULT NULL,
  `task_title`  VARCHAR(100) DEFAULT NULL,
  `reviewer_id` VARCHAR(32)  DEFAULT NULL,
  `reviewer`    VARCHAR(50)  DEFAULT NULL,
  `reviewee_id` VARCHAR(32)  DEFAULT NULL,
  `reviewee`    VARCHAR(50)  DEFAULT NULL,
  `rating`      INT          DEFAULT 5,
  `content`     VARCHAR(500) DEFAULT NULL,
  `date`        VARCHAR(20)  DEFAULT NULL,
  `verified`    TINYINT      DEFAULT 0 COMMENT '管理端是否已核验 0/1',
  `create_time` DATETIME     DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_eval_reviewee` (`reviewee_id`),
  KEY `idx_eval_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户评价';

-- ------------------------------------------------------------
-- 9. 系统消息（按会话分组存储）
-- ------------------------------------------------------------
CREATE TABLE `sys_message` (
  `id`              VARCHAR(32)  NOT NULL,
  `conversation_id` VARCHAR(32)  NOT NULL,
  `user_id`         VARCHAR(32)  NOT NULL COMMENT '所属用户（当前登录人）',
  `name`            VARCHAR(50)  DEFAULT NULL COMMENT '会话对方名称',
  `avatar`          VARCHAR(8)   DEFAULT NULL,
  `type`            VARCHAR(20)  DEFAULT 'task' COMMENT 'task/system',
  `task_title`      VARCHAR(100) DEFAULT NULL COMMENT '关联任务或公告标题',
  `content`         VARCHAR(500) DEFAULT NULL,
  `direction`       VARCHAR(10)  DEFAULT 'in' COMMENT 'in=对方发来，out=我发出',
  `is_read`         TINYINT      DEFAULT 0,
  `time_label`      VARCHAR(30)  DEFAULT NULL COMMENT '展示时间',
  `create_time`     DATETIME     DEFAULT NULL,
  `sort_no`         INT          DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_msg_conversation` (`conversation_id`, `sort_no`),
  KEY `idx_msg_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统消息';

-- ------------------------------------------------------------
-- 10. 平台配置（管理端「系统设置」的持久化，也是匹配算法的权重来源）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `sys_config`;
CREATE TABLE `sys_config` (
  `config_key`   VARCHAR(64)  NOT NULL COMMENT '配置键，如 weightDistance',
  `config_value` VARCHAR(255) DEFAULT NULL,
  `remark`       VARCHAR(255) DEFAULT NULL,
  `update_time`  DATETIME     DEFAULT NULL,
  PRIMARY KEY (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台配置项';

SET FOREIGN_KEY_CHECKS = 1;
