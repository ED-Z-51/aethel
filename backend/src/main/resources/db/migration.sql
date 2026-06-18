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

-- 2026-06-15: plan_phases 表新增 daily_hours 列（各阶段独立每日可用小时）
-- NULL 表示沿用 plans.daily_hours 全局默认值
ALTER TABLE plan_phases ADD COLUMN daily_hours DECIMAL(4,1) DEFAULT NULL COMMENT '本阶段每日可用小时数，NULL表示沿用规划的全局默认值';

-- 2026-06-16: 清理 adjustments 表（手动规划时代不再需要AI调整建议）
DROP TABLE IF EXISTS `adjustments`;

-- 2026-06-16: 清理废弃表（adjustments 已不再使用）
DROP TABLE IF EXISTS `adjustments`;

-- 2026-06-16: 清理未知来源的备份表
DROP TABLE IF EXISTS `plan_backup`;

-- 2026-06-17: todos 表新增 estimated_minutes 列（支持时间加权完成率）
ALTER TABLE todos ADD COLUMN estimated_minutes INT DEFAULT 0 COMMENT '预计时长（分钟），0表示未设置';

-- 2026-06-17: 清空所有表数据（重置测试环境）
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE daily_reports;
TRUNCATE TABLE task_change_log;
TRUNCATE TABLE task_completions;
TRUNCATE TABLE plan_tasks;
TRUNCATE TABLE plan_phases;
TRUNCATE TABLE plans;
TRUNCATE TABLE agent_reports;
TRUNCATE TABLE agents;
TRUNCATE TABLE chat_messages;
TRUNCATE TABLE todos;
TRUNCATE TABLE timers;
TRUNCATE TABLE pomodoro_records;
TRUNCATE TABLE user_profiles;
TRUNCATE TABLE user_api_keys;
TRUNCATE TABLE users;
SET FOREIGN_KEY_CHECKS = 1;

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
