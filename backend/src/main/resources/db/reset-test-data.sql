-- ============================================================
-- 《以太伙伴 Aethel》开发环境测试数据重置脚本
-- 用途：仅用于本地/测试环境清空业务数据，正式迁移请使用 migration.sql
-- 使用方法: mysql -u root -p aethel < reset-test-data.sql
-- ============================================================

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
