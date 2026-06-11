-- ============================================================
-- 《以太伙伴 Aethel》数据库 Schema
-- ============================================================
-- 数据库：MySQL 8.0（开发）/ PostgreSQL 15+（部署）
-- 设计原则：
--   1. 所有主键使用 UUID（VARCHAR(36)）
--   2. 所有时间字段使用 TIMESTAMP
--   3. 数据表之间通过 user_id 外键关联
--   4. 规划相关表（plans/plan_phases/plan_tasks）由人员A维护
--   5. 工具相关表（timers/pomodoro_records/todos）由人员B维护
-- ============================================================

-- ── 用户画像表（版本2.0新增） ──
-- 存储结构化用户画像，每次对话自动加载到 System Prompt
CREATE TABLE IF NOT EXISTS user_profiles (
    profile_id      VARCHAR(36) PRIMARY KEY,
    user_id         VARCHAR(36) NOT NULL UNIQUE,

    -- 用户画像（信息包 Part 2 核心）
    goal            TEXT NOT NULL,                 -- 终极目标描述
    target_school   VARCHAR(100),                  -- 目标院校
    target_major    VARCHAR(100),                  -- 目标专业
    exam_subjects   TEXT,                          -- 考试科目（JSON 数组）
    background      TEXT,                          -- 个人背景
    strength_tags   TEXT,                          -- 优势标签（JSON，含置信度）
    weakness_tags   TEXT,                          -- 弱点标签（JSON，含置信度）

    -- 动态状态
    current_phase   VARCHAR(50),                   -- 当前阶段名称
    daily_capacity  DECIMAL(4,1),                  -- 每日可持续学习时长
    strategy_notes  TEXT,                          -- 各科核心策略
    risk_factors    TEXT,                          -- 当前风险点（JSON 数组）
    summary         TEXT,                          -- 信息包摘要（AI 叙事文本，v2.1）
    change_log      TEXT,                          -- 最近 N 次变更记录（JSON）

    -- 元信息
    version         VARCHAR(10) DEFAULT 'v1.0',
    last_updated    TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 用户表（人员A维护） ──
-- 存储用户账号信息，认证模块核心表
CREATE TABLE IF NOT EXISTS users (
    user_id VARCHAR(36) PRIMARY KEY,         -- 用户唯一标识（UUID）
    username VARCHAR(50) UNIQUE NOT NULL,    -- 用户名（唯一索引）
    password VARCHAR(255) NOT NULL,          -- 密码（BCrypt 加密）
    email VARCHAR(100),                      -- 邮箱（选填）
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ── 规划表（人员A维护） ──
-- 存储用户创建的长期规划，一个用户可有多个规划
CREATE TABLE IF NOT EXISTS plans (
    plan_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    goal TEXT NOT NULL,                      -- 目标描述
    duration_weeks INTEGER,                  -- 预计周期（周）
    daily_hours NUMERIC(4,1),                -- 每日可用时间
    current_level TEXT,                      -- 当前水平描述
    status VARCHAR(20) DEFAULT 'active',     -- active/paused/completed
    version VARCHAR(10) DEFAULT 'v1.0',      -- 版本号（调整时递增）
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 规划阶段表（人员A维护） ──
-- 规划分解为多个阶段，每个阶段有起止周数和时间范围
CREATE TABLE IF NOT EXISTS plan_phases (
    phase_id VARCHAR(36) PRIMARY KEY,
    plan_id VARCHAR(36) NOT NULL,            -- 所属规划
    name VARCHAR(200) NOT NULL,              -- 阶段名称（如"第一阶段：基础夯实"）
    description TEXT,                        -- 阶段描述
    week_start INTEGER NOT NULL,             -- 起始周数
    week_end INTEGER NOT NULL,               -- 结束周数
    start_date DATE,                         -- 实际开始日期
    end_date DATE,                           -- 实际结束日期
    progress NUMERIC(4,3) DEFAULT 0,         -- 进度（0-1.000）
    status VARCHAR(20) DEFAULT NULL,         -- 手动状态覆盖(completed/active/pending)
    FOREIGN KEY (plan_id) REFERENCES plans(plan_id) ON DELETE CASCADE
);

-- ── 规划任务表（人员A维护） ──
-- 阶段内的具体任务项，可被同步为 Todo
CREATE TABLE IF NOT EXISTS plan_tasks (
    task_id VARCHAR(36) PRIMARY KEY,
    phase_id VARCHAR(36) NOT NULL,           -- 所属阶段
    plan_id VARCHAR(36) NOT NULL,            -- 所属规划
    title VARCHAR(200) NOT NULL,             -- 任务标题
    type VARCHAR(20) DEFAULT NULL,           -- @deprecated 由 task_category 替代；旧值: daily/weekly/milestone/goal
    priority VARCHAR(5) DEFAULT 'P1',        -- P0(必须)/P1(建议)/P2(有余力)
    estimated_minutes INTEGER,               -- 预估耗时（分钟）
    completed BOOLEAN DEFAULT FALSE,         -- 是否完成
    FOREIGN KEY (phase_id) REFERENCES plan_phases(phase_id) ON DELETE CASCADE,
    FOREIGN KEY (plan_id) REFERENCES plans(plan_id) ON DELETE CASCADE
);

-- ── 番茄钟运行表（人员B维护） ──
-- 存储当前正在运行或最近运行的番茄钟状态（只保留活跃记录）
CREATE TABLE IF NOT EXISTS timers (
    timer_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    task_name VARCHAR(100),                  -- 关联任务名称
    task_id VARCHAR(36),                     -- 关联任务 ID（来自 plan_tasks 或 todos）
    tag VARCHAR(50),                         -- 标签（如"英语"、"数学"）
    duration_minutes INTEGER DEFAULT 25,     -- 设定时长（分钟）
    start_time TIMESTAMP,                    -- 开始时间
    end_time TIMESTAMP,                      -- 预计结束时间
    status VARCHAR(20) DEFAULT 'running',    -- running/paused/completed
    elapsed_seconds INTEGER DEFAULT 0,       -- 已用秒数（暂停时记录）
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 番茄钟完成记录表（人员B维护） ──
-- 番茄钟完成（或中断）时写入，供统计和看板使用
CREATE TABLE IF NOT EXISTS pomodoro_records (
    record_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    timer_id VARCHAR(36),                    -- 来源番茄钟 ID
    task_name VARCHAR(100),                  -- 任务名称
    task_id VARCHAR(36),                     -- 关联任务 ID
    tag VARCHAR(50),                         -- 标签
    duration_seconds INTEGER,                -- 实际专注时长（秒）
    status VARCHAR(20) DEFAULT 'completed',  -- completed/interrupted
    completed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── Todo 待办表（人员B维护） ──
-- 待办事项，可从规划自动同步（source=planning）或手动添加（source=manual）
CREATE TABLE IF NOT EXISTS todos (
    todo_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    title VARCHAR(200) NOT NULL,             -- 任务标题
    priority VARCHAR(5) DEFAULT 'P1',        -- P0(必须)/P1(建议)/P2(有余力)
    stage VARCHAR(100),                      -- 所属阶段名称
    source VARCHAR(20) DEFAULT 'manual',     -- planning(规划同步)/manual(手动添加)
    plan_task_id VARCHAR(36),                -- 关联的规划任务 ID
    status VARCHAR(20) DEFAULT 'pending',    -- pending/completed
    due_date DATE,                           -- 截止日期
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,                  -- 完成时间
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 定制 Agent 表（人员A维护） ──
-- 用户创建的个性化 Agent，可关联主规划
CREATE TABLE IF NOT EXISTS agents (
    agent_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    name VARCHAR(100) NOT NULL,              -- Agent 名称
    role VARCHAR(50),                        -- 角色类型（知识教练型/心理陪伴型/效率监督型）
    type VARCHAR(20) DEFAULT 'custom',       -- planning/custom
    linked_to_main_goal BOOLEAN DEFAULT FALSE, -- 是否关联主规划
    status VARCHAR(20) DEFAULT 'active',     -- active/inactive
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── Agent 简报/报告表（版本 2.0 Phase 3 新增） ──
-- 定制 Agent 生成的结构化能力报告，同步到规划 Agent
CREATE TABLE IF NOT EXISTS agent_reports (
    report_id           VARCHAR(36) PRIMARY KEY,
    agent_id            VARCHAR(36) NOT NULL,
    user_id             VARCHAR(36) NOT NULL,
    report_type         VARCHAR(30),                -- weekly_assessment / capability_change
    period_start        DATE,
    period_end          DATE,

    -- 结构化报告内容（JSON）
    capability_changes  TEXT,                       -- [{ "skill": "定语从句", "level": 3, "trend": "improving" }]
    weakness_tags       TEXT,                       -- ["倒装句识别", "推断题"]
    key_metrics         TEXT,                       -- { "accuracy": 0.65, "avg_time": 120 }
    tactical_suggestion TEXT,                       -- "建议每日增加15分钟专项训练"

    status              VARCHAR(20) DEFAULT 'pending', -- pending / synced / applied
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    synced_at           TIMESTAMP,

    FOREIGN KEY (agent_id) REFERENCES agents(agent_id),
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 对话消息表（人员A维护） ──
-- 存储用户与 AI 的对话记录，用于记忆系统和上下文恢复
CREATE TABLE IF NOT EXISTS chat_messages (
    message_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    conversation_id VARCHAR(100) NOT NULL,   -- 会话分组 ID（格式: chat_{userId}_{date}）
    role VARCHAR(20) NOT NULL,               -- user/assistant
    content TEXT NOT NULL,                   -- 消息内容
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 规划任务分类扩展字段（版本 2.2 新增） ──
-- 将 AI 规划任务分为三类（phase_goal / daily_recurring / milestone / weekly）
-- 实现从 plan_tasks 到日历/Todo/番茄钟的分流
ALTER TABLE plan_tasks ADD COLUMN IF NOT EXISTS task_category VARCHAR(20) DEFAULT 'daily_recurring';
ALTER TABLE plan_tasks ADD COLUMN IF NOT EXISTS milestone_date DATE;
ALTER TABLE plan_tasks ADD COLUMN IF NOT EXISTS weekly_schedule VARCHAR(50);
ALTER TABLE plan_tasks ADD COLUMN IF NOT EXISTS weekly_target INTEGER;
ALTER TABLE plan_tasks ADD COLUMN IF NOT EXISTS weekly_completed INTEGER DEFAULT 0;

-- ── 每日任务完成记录表（版本 2.2 新增） ──
-- 记录 daily_recurring 任务按天的完成状态
-- 替代预创建 todo 的方式，实现轻量完成追踪
CREATE TABLE IF NOT EXISTS task_completions (
    completion_id   VARCHAR(36) PRIMARY KEY,
    user_id         VARCHAR(36) NOT NULL,
    plan_task_id    VARCHAR(36) NOT NULL,
    completion_date DATE NOT NULL,
    completed       BOOLEAN DEFAULT TRUE,
    completed_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    UNIQUE KEY uk_user_task_date (user_id, plan_task_id, completion_date),
    FOREIGN KEY (user_id) REFERENCES users(user_id),
    FOREIGN KEY (plan_task_id) REFERENCES plan_tasks(task_id)
);

-- ── 调整记录表（人员A维护） ──
-- 记录 AI 生成的规划调整建议及用户反馈
CREATE TABLE IF NOT EXISTS adjustments (
    adjustment_id VARCHAR(36) PRIMARY KEY,
    plan_id VARCHAR(36) NOT NULL,            -- 关联规划
    user_id VARCHAR(36) NOT NULL,            -- 所属用户
    reason TEXT,                             -- 调整原因
    suggested_changes JSON,                      -- 建议变更（JSON 数组）
    ai_reasoning TEXT,                       -- AI 推理过程
    intention_tag VARCHAR(50),               -- 意图标签（时间压力/进度超前等）
    intention_confirmed BOOLEAN,             -- 用户是否确认意图
    status VARCHAR(20) DEFAULT 'pending',    -- pending/accepted/rejected
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (plan_id) REFERENCES plans(plan_id),
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 操作变更日志表（版本2.0 新增） ──
-- 记录用户对所有任务/阶段/待办的手动增删改操作，供AI日报复盘分析
-- 与 adjustments 表职责分离：adjustments 记录AI建议，此表记录用户实际行动
CREATE TABLE IF NOT EXISTS task_change_log (
    log_id      VARCHAR(36) PRIMARY KEY,
    user_id     VARCHAR(36) NOT NULL,

    -- 变更主体
    target_type VARCHAR(30) NOT NULL,          -- task / phase / milestone / todo
    target_id   VARCHAR(36),                   -- 被操作对象的 ID
    action      VARCHAR(20) NOT NULL,          -- create / update / delete / complete / ignore

    -- 详细变更内容（JSON，记录字段级差异）
    changes     TEXT,                          -- [{"field":"title","old":"背单词","new":"背词组"}, ...]

    -- 变更摘要（供 AI 快速阅读的自然语言描述）
    summary     TEXT,                          -- "背单词 从30min改为60min"

    -- 元信息
    source      VARCHAR(20) DEFAULT 'manual',  -- planning_page / calendar / todo / timer
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    INDEX idx_user_time (user_id, created_at DESC),
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- ── 性能优化索引（版本 2.2+ 新增） ──
-- 优化高频查询路径：日历日期范围、对话列表聚合、任务分类筛选、完成记录日期范围
-- 注意：这些索引是 ADDITIVE 的，不会影响已有功能
-- 覆盖以下查询热点:
--   TodoMapper.findByUserIdAndDueDateBetween()
--   ChatMessageMapper.findRecentConversations() / findByConversationId()
--   TaskCompletionMapper.findByUserIdAndDateRange()
--   PlanTaskMapper.findByPhaseIdAndCategory()
-- 首次建库时执行，已存在的索引会被自动跳过
CREATE INDEX idx_todos_user_due ON todos(user_id, due_date);
CREATE INDEX idx_messages_user_conv_created ON chat_messages(user_id, conversation_id, created_at);
CREATE INDEX idx_completions_user_date ON task_completions(user_id, completion_date);
CREATE INDEX idx_plan_tasks_phase_category ON plan_tasks(phase_id, task_category);