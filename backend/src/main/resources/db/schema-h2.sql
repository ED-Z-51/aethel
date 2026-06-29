-- Aethel H2 数据库建表脚本（简化版，无外键约束）
-- 用于桌面独立模式（--spring.profiles.active=h2）

CREATE TABLE IF NOT EXISTS users (
    user_id VARCHAR(36) PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_profiles (
    profile_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    goal TEXT,
    target_school VARCHAR(100),
    target_major VARCHAR(100),
    background TEXT,
    strength_tags TEXT,
    weakness_tags TEXT,
    current_phase VARCHAR(50),
    daily_capacity DECIMAL(4,1),
    strategy_notes TEXT,
    risk_factors TEXT,
    summary TEXT,
    version VARCHAR(10) DEFAULT 'v1.0',
    last_updated TIMESTAMP,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS plans (
    plan_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    goal TEXT NOT NULL,
    duration_weeks INTEGER,
    daily_hours DECIMAL(4,1),
    current_level VARCHAR(100),
    status VARCHAR(20) DEFAULT 'active',
    version VARCHAR(10) DEFAULT 'v1.0',
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS plan_phases (
    phase_id VARCHAR(36) PRIMARY KEY,
    plan_id VARCHAR(36) NOT NULL,
    plan_version VARCHAR(10),
    name VARCHAR(100) NOT NULL,
    description TEXT,
    week_start INTEGER,
    week_end INTEGER,
    start_date DATE,
    end_date DATE,
    daily_hours DECIMAL(4,1),
    status VARCHAR(20),
    progress DECIMAL(5,3) DEFAULT 0
);

CREATE TABLE IF NOT EXISTS plan_tasks (
    task_id VARCHAR(36) PRIMARY KEY,
    phase_id VARCHAR(36) NOT NULL,
    plan_id VARCHAR(36) NOT NULL,
    plan_version VARCHAR(10),
    title VARCHAR(255) NOT NULL,
    type VARCHAR(20),
    task_category VARCHAR(20) DEFAULT 'daily_recurring',
    priority VARCHAR(10) DEFAULT 'P1',
    estimated_minutes INTEGER,
    completed BOOLEAN DEFAULT FALSE,
    milestone_date DATE,
    weekly_schedule VARCHAR(50),
    weekly_target INTEGER,
    weekly_completed INTEGER DEFAULT 0
);

CREATE TABLE IF NOT EXISTS task_completions (
    completion_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    plan_task_id VARCHAR(36) NOT NULL,
    plan_id VARCHAR(36),
    plan_version VARCHAR(10),
    completion_date DATE NOT NULL,
    completed BOOLEAN DEFAULT TRUE,
    completed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS task_change_log (
    log_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    target_type VARCHAR(30),
    target_id VARCHAR(36),
    action VARCHAR(20),
    changes TEXT,
    summary TEXT,
    source VARCHAR(50),
    plan_id VARCHAR(36),
    plan_version VARCHAR(10),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS todos (
    todo_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    plan_task_id VARCHAR(36),
    title VARCHAR(255) NOT NULL,
    priority VARCHAR(10) DEFAULT 'P1',
    stage VARCHAR(100),
    source VARCHAR(30) DEFAULT 'manual',
    status VARCHAR(20) DEFAULT 'pending',
    due_date DATE,
    completed_at TIMESTAMP,
    estimated_minutes INTEGER DEFAULT 0,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS chat_messages (
    message_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    conversation_id VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS agents (
    agent_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    name VARCHAR(100) NOT NULL,
    role VARCHAR(100),
    description TEXT,
    system_prompt TEXT,
    linked_to_main_goal BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS agent_reports (
    report_id VARCHAR(36) PRIMARY KEY,
    agent_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    report_type VARCHAR(30),
    period_start DATE,
    period_end DATE,
    capability_changes TEXT,
    weakness_tags TEXT,
    key_metrics TEXT,
    tactical_suggestion TEXT,
    status VARCHAR(20) DEFAULT 'new',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    synced_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS pomodoro_records (
    record_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    timer_id VARCHAR(36),
    task_id VARCHAR(36),
    task_name VARCHAR(255),
    tag VARCHAR(50),
    duration_seconds INTEGER DEFAULT 1500,
    status VARCHAR(20) DEFAULT 'completed',
    started_at TIMESTAMP,
    completed_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS timers (
    timer_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    task_id VARCHAR(36),
    task_name VARCHAR(255),
    tag VARCHAR(50),
    duration_seconds INTEGER DEFAULT 1500,
    status VARCHAR(20) DEFAULT 'idle',
    started_at TIMESTAMP,
    paused_at TIMESTAMP,
    resume_at TIMESTAMP,
    remaining_seconds INTEGER,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS daily_reports (
    report_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    report_date DATE NOT NULL,
    content TEXT,
    ai_insight TEXT,
    adjustment_summary TEXT,
    status VARCHAR(20) DEFAULT 'final',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_api_keys (
    key_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL UNIQUE,
    api_key TEXT NOT NULL,
    api_url VARCHAR(500),
    model VARCHAR(100),
    provider VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 索引
CREATE INDEX IF NOT EXISTS idx_todos_user_due ON todos(user_id, due_date);
CREATE INDEX IF NOT EXISTS idx_messages_user_conv_created ON chat_messages(user_id, conversation_id, created_at);
CREATE INDEX IF NOT EXISTS idx_completions_user_date ON task_completions(user_id, completion_date);
CREATE INDEX IF NOT EXISTS idx_plan_tasks_phase_category ON plan_tasks(phase_id, task_category);
CREATE INDEX IF NOT EXISTS idx_plans_user_status ON plans(user_id, status);
CREATE INDEX IF NOT EXISTS idx_plan_phases_plan ON plan_phases(plan_id);
