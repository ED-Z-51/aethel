-- ============================================================
-- 《以太伙伴 Aethel》数据库迁移脚本
-- 用途：从旧版 schema 升级到最新版（不丢失数据）
-- 使用方法: mysql -u root -p aethel < migration.sql
-- ============================================================

-- agents 表新增 description 列（用于自定义 Agent 行为描述）
-- 注：若已存在则报错 "Duplicate column"，可忽略
ALTER TABLE agents ADD COLUMN description TEXT COMMENT '用户自定义描述，注入 Agent System Prompt';
