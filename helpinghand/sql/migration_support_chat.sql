-- 平台客服固定会话表（搭把手）
-- 执行：mysql -uroot -p123456 helpinghand < sql/migration_support_chat.sql

CREATE TABLE IF NOT EXISTS cs_support_message (
  id            VARCHAR(40)  NOT NULL COMMENT '消息ID（CS+时间+随机数）',
  user_id       VARCHAR(40)  NOT NULL COMMENT '所属用户ID',
  role          VARCHAR(16)  NOT NULL COMMENT 'user / support',
  content       TEXT         NOT NULL COMMENT '完整文本：用户侧为 文字（语种），客服侧为模型原文',
  text          TEXT         NULL COMMENT '用户正文（去掉语种后缀）',
  language_code VARCHAR(16)  NULL COMMENT '语种代码',
  language_name VARCHAR(32)  NULL COMMENT '语种展示名',
  create_time   DATETIME(3)  NOT NULL COMMENT '创建时间（毫秒精度，保证同一轮问答的先后顺序）',
  PRIMARY KEY (id),
  KEY idx_support_user_time (user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='平台客服固定会话消息';