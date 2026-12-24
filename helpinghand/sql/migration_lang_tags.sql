-- ============================================================
-- 搭把手 · 迁移脚本：悬赏任务 / 用户的「沟通语言标签」（用户自由填写）
-- 用法：mysql -uroot -p helpinghand < migration_lang_tags.sql
-- 特点：可重复执行（先查 information_schema 再决定是否加列；回填只针对 NULL 行）
-- 说明：
--   1) reward_task.lang_tags、sys_user.lang_tags 均为 VARCHAR(255)，存逗号分隔的用户原文；
--   2) 不修改、不删除任何既有列，不影响老接口与老数据；
--   3) 历史任务没有语言标签时接口返回空数组 []，前端显示「未指定」，不会空指针。
-- ============================================================

USE `helpinghand`;
SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 1. reward_task.lang_tags
-- ------------------------------------------------------------
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reward_task' AND COLUMN_NAME = 'lang_tags'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `reward_task` ADD COLUMN `lang_tags` VARCHAR(255) DEFAULT NULL COMMENT ''沟通语言标签（用户自由填写），逗号分隔'' AFTER `tags`',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 2. sys_user.lang_tags（个人常用沟通语言偏好，可选）
-- ------------------------------------------------------------
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'lang_tags'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `sys_user` ADD COLUMN `lang_tags` VARCHAR(255) DEFAULT NULL COMMENT ''常用沟通语言标签（个人偏好，用户自由填写），逗号分隔'' AFTER `intro`',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 3. 老数据回填（只更新 lang_tags IS NULL 的行，重复执行不会覆盖用户已填内容）
-- ------------------------------------------------------------
-- 3.1 任务：按演示数据语义补上「示例语言标签」，便于筛选 / 匹配演示
UPDATE `reward_task` SET `lang_tags` = '中文,英语'
 WHERE `lang_tags` IS NULL AND `id` IN ('DS2026003', 'DS2026010', 'DS2026016', 'DS2026022', 'DS2026023', 'DS2026027', 'DS2026032');
UPDATE `reward_task` SET `lang_tags` = '中英双语'
 WHERE `lang_tags` IS NULL AND `id` IN ('DS2026025');
UPDATE `reward_task` SET `lang_tags` = '粤语,中文'
 WHERE `lang_tags` IS NULL AND `id` IN ('DS2026007', 'DS2026041', 'DS2026042');
UPDATE `reward_task` SET `lang_tags` = '手语,中文'
 WHERE `lang_tags` IS NULL AND `id` IN ('DS2026037');
UPDATE `reward_task` SET `lang_tags` = '中文'
 WHERE `lang_tags` IS NULL;

-- 3.2 用户：默认「中文」，演示账号与语言相关用户补上英语 / 粤语
UPDATE `sys_user` SET `lang_tags` = '中文,英语'
 WHERE `lang_tags` IS NULL AND `id` IN ('U2026001', 'U2026002', 'U2026015', 'U2026024');
UPDATE `sys_user` SET `lang_tags` = '中文,粤语'
 WHERE `lang_tags` IS NULL AND `id` IN ('U2026025');
UPDATE `sys_user` SET `lang_tags` = '中文'
 WHERE `lang_tags` IS NULL;