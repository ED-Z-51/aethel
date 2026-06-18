# 当前 API 接口总览 — Aethel

> **创建日期**: 2026-06-18
> **用途**: 替代早期 `人员A接口文档.md` / `人员B接口文档.md`，作为当前 Vue 版本联调速查。

---

## 通用约定

- Base URL: `/api`
- 响应格式: `{"code": 200, "message": "string", "data": ...}`
- 认证方式: `Authorization: Bearer {token}`
- 前端统一封装: `frontend-vue/src/api/index.js`

## 认证

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| POST | `/auth/register` | 注册 |
| POST | `/auth/login` | 登录 |

## 规划 Agent

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| POST | `/agent/chat` | 规划 Agent 对话 |
| POST | `/agent/generate-plan` | 快速生成规划 |
| POST | `/agent/plan-draft` | 生成规划草案 |
| POST | `/agent/check-draft` | 检查/补齐规划草案 |
| POST | `/agent/extract-plan` | 从对话提取规划 |
| POST | `/agent/daily-review` | 生成日报总结 |
| POST | `/agent/daily-review/process` | 处理日报决策树分支 |
| POST | `/agent/daily-review/finalize` | 确认日报并写入报告/画像 |

## 规划管理

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/plans/current` | 获取当前规划 |
| POST | `/plans/phases` | 新增阶段 |
| PUT | `/plans/phases` | 更新阶段 |
| DELETE | `/plans/phases/{phaseId}` | 删除阶段 |
| POST | `/plans/tasks` | 新增规划任务 |
| PUT | `/plans/tasks` | 更新规划任务 |
| DELETE | `/plans/tasks/{taskId}` | 删除规划任务 |

## 日历

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/calendar/phases` | 获取阶段、里程碑、每日任务 |
| POST | `/calendar/completions` | 勾选/取消 daily_recurring 完成状态 |
| POST | `/calendar/ignore-daily-task` | 忽略某天或后续每日任务 |

## Todo

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/todos` | Todo 列表，支持 status/source/date |
| POST | `/todos` | 新增 Todo |
| PUT | `/todos/{todoId}` | 更新 Todo |
| PATCH | `/todos/{todoId}/complete` | 切换完成状态 |
| DELETE | `/todos/{todoId}` | 删除 Todo |
| GET | `/todos/daily-summary` | 每日完成率汇总 |

## 番茄钟

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| POST | `/timer/start` | 开始番茄钟 |
| POST | `/timer/pause` | 暂停 |
| POST | `/timer/resume` | 恢复 |
| POST | `/timer/complete` | 完成 |
| GET | `/timer/current` | 当前计时器 |
| GET | `/timer/today` | 今日番茄钟记录 |

## 仪表盘与报告

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/dashboard/metrics` | 仪表盘聚合指标 |
| GET | `/reports/daily` | 日报 |
| GET | `/reports/period?period=weekly|monthly` | 周报/月报 |
| GET | `/reports/daily-history` | 日报历史 |
| GET | `/reports/zero-days` | 零封监测 |
| GET | `/stats/summary` | 统计摘要 |

## 记忆系统

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/memory/recent` | 最近对话列表 |
| GET | `/memory/profile` | 获取用户画像 |
| PUT | `/memory/profile` | 手动更新用户画像 |
| GET | `/memory/info-package` | 导出 Agent 信息包 |
| POST | `/memory/info-package/import` | 导入 Agent 信息包 |
| POST | `/memory/profile/tags/correct` | 校正画像标签 |

## 定制 Agent

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/agents` | Agent 列表 |
| POST | `/agents` | 创建 Agent |
| PUT | `/agents/{agentId}` | 更新 Agent |
| DELETE | `/agents/{agentId}` | 删除 Agent |
| PATCH | `/agents/{agentId}/link` | 设置是否关联主目标 |
| GET | `/agents/{agentId}/greeting` | 获取 Agent 开场白 |
| POST | `/agents/{agentId}/chat` | 定制 Agent 对话 |

## Agent 报告

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| POST | `/agents/reports/generate/{agentId}` | 生成能力报告 |
| POST | `/agents/reports/sync/{reportId}` | 手动同步报告到信息包 |
| DELETE | `/agents/reports/{reportId}` | 删除报告 |
| GET | `/agents/reports/all` | 全部报告 |
| GET | `/agents/reports/pending` | 待处理报告（status=new） |
| GET | `/agents/reports/recent` | 最近报告 |

## 设置

| 方法 | 路径 | 说明 |
|:-----|:-----|:-----|
| GET | `/api-keys` | 获取当前模型配置 |
| POST | `/api-keys` | 保存 API Key/地址/模型 |
| DELETE | `/api-keys` | 删除配置 |
