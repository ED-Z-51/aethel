-- ============================================================
-- 《以太伙伴 Aethel》数据库迁移脚本
-- 用途：从旧版 schema 升级到最新版（不丢失数据）
-- 使用方法: mysql -u root -p aethel < migration.sql
-- ============================================================

-- agents 表新增 description 列（用于自定义 Agent 行为描述）
-- 注：若已存在则报错 "Duplicate column"，可忽略
ALTER TABLE agents ADD COLUMN description TEXT COMMENT '用户自定义描述，注入 Agent System Prompt';

-- 2026-06-14: user_api_keys 表补充 provider 列（实体映射需要）
ALTER TABLE user_api_keys ADD COLUMN provider VARCHAR(50) DEFAULT 'custom' COMMENT 'API 提供商' AFTER user_id;

-- ============================================================
-- daily_reports 表：日报历史
-- ============================================================
CREATE TABLE IF NOT EXISTS `daily_reports` (
  `report_id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `report_date` date NOT NULL,
  `content` json NOT NULL COMMENT '日报完整内容（JSON：执行详情+调整记录+AI洞察+最终结论）',
  `ai_insight` text COMMENT 'AI 洞察文本',
  `adjustment_summary` text COMMENT '调整摘要',
  `status` varchar(20) DEFAULT 'final' COMMENT 'draft / final',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`report_id`),
  UNIQUE KEY `uk_user_date` (`user_id`,`report_date`),
  KEY `idx_report_user_date` (`user_id`,`report_date` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
