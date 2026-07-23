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

-- 2026-06-16: 清理未知来源的备份表
DROP TABLE IF EXISTS `plan_backup`;

-- 2026-06-17: todos 表新增 estimated_minutes 列（支持时间加权完成率）
ALTER TABLE todos ADD COLUMN estimated_minutes INT DEFAULT 0 COMMENT '预计时长（分钟），0表示未设置';

-- 2026-06-18: agent_reports 状态机统一为 new -> in_info_package -> archived
ALTER TABLE agent_reports MODIFY COLUMN status VARCHAR(20) DEFAULT 'new';
UPDATE agent_reports SET status = 'new' WHERE status = 'pending';
UPDATE agent_reports SET status = 'in_info_package' WHERE status = 'synced';

-- 2026-06-22: 规划版本绑定。已有库执行时若列已存在，可忽略 Duplicate column 报错。
ALTER TABLE plan_phases ADD COLUMN plan_version VARCHAR(10) DEFAULT 'v1.0' COMMENT '所属规划版本' AFTER plan_id;
ALTER TABLE plan_tasks ADD COLUMN plan_version VARCHAR(10) DEFAULT 'v1.0' COMMENT '所属规划版本' AFTER plan_id;
ALTER TABLE task_change_log ADD COLUMN plan_id VARCHAR(36) DEFAULT NULL COMMENT '关联规划ID' AFTER target_id;
ALTER TABLE task_change_log ADD COLUMN plan_version VARCHAR(10) DEFAULT NULL COMMENT '关联规划版本' AFTER plan_id;
ALTER TABLE task_completions ADD COLUMN plan_id VARCHAR(36) DEFAULT NULL COMMENT '任务所属规划ID快照' AFTER plan_task_id;
ALTER TABLE task_completions ADD COLUMN plan_version VARCHAR(10) DEFAULT NULL COMMENT '任务所属规划版本快照' AFTER plan_id;

-- 2026-07-03: plan_tasks 新增 effective_end_date 列（"次日生效"方案）
-- 规划调整时旧任务标记当天为截止日，新任务不设值（NULL=长期有效）
-- TaskAggregationService 按日期过滤：effective_end_date IS NULL OR effective_end_date >= 查询日期
ALTER TABLE plan_tasks ADD COLUMN effective_end_date DATE DEFAULT NULL COMMENT '有效截止日期，NULL=长期有效，有值=该日期后不再用于日报/日历统计';

-- 2026-07-06: todos 新增 start_date 列（支持连续多天任务）
-- start_date + due_date 构成日期范围，默认为 NULL（=仅当天）
ALTER TABLE todos ADD COLUMN start_date DATE DEFAULT NULL COMMENT '起始日期，与due_date配合支持连续多天任务' AFTER due_date;

-- 2026-07-07: user_profiles 新增 daily_reset_time 列（自定义日重置时间）
ALTER TABLE user_profiles ADD COLUMN daily_reset_time TIME DEFAULT '00:00:00' COMMENT '日重置时间，在此时间之前的工作计入前一天' AFTER summary;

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

-- conversation_summaries 表（对话上下文滑动窗口摘要系统，2026-07-20 新增）
CREATE TABLE IF NOT EXISTS `conversation_summaries` (
  `summary_id` varchar(64) NOT NULL,
  `conversation_id` varchar(64) NOT NULL COMMENT '会话 ID',
  `user_id` varchar(64) NOT NULL COMMENT '用户 ID',
  `summary_text` text NOT NULL COMMENT '摘要内容',
  `start_round` int NOT NULL COMMENT '覆盖的起始轮次（1-based）',
  `end_round` int NOT NULL COMMENT '覆盖的结束轮次',
  `summary_level` int DEFAULT '1' COMMENT '1=细粒度, 2=归档',
  `message_count` int NOT NULL COMMENT '覆盖的消息数',
  `token_estimate` int DEFAULT '0' COMMENT '原始消息字符数估算',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  PRIMARY KEY (`summary_id`),
  KEY `idx_conv_round` (`conversation_id`, `start_round`),
  KEY `idx_user_conv` (`user_id`, `conversation_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- v2.4 重复周期扩展：plan_tasks 新增 repeat_type 和 repeat_config 列
-- ============================================================
ALTER TABLE plan_tasks ADD COLUMN repeat_type VARCHAR(20) DEFAULT NULL COMMENT '重复周期类型：daily/weekly/interval/odd_day/even_day/weekday/weekend/monthly/custom';
ALTER TABLE plan_tasks ADD COLUMN repeat_config VARCHAR(200) DEFAULT NULL COMMENT '重复周期配置（JSON）：interval→{"interval_days":3}, monthly→{"month_day":15}, custom→{"cron":"..."}或{"days":[1,3,5]}';
