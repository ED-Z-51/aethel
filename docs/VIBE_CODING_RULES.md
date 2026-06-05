# 🎯 Vibe Coding AI 行为约束规范

> **版本**: v1.1 | **适用范围**: 所有参与本项目的 AI 助手及人类开发者
> **更新记录**: v1.1 — 新增 DEVELOPMENT_LOG.md 为必读动态文档，更新启动流程和检查清单
> **核心理念**: 小步提交 · 先测后交 · 文档同步 · 分工协作

---

## 目录

1. [总则：AI 行为底线](#1-总则ai-行为底线)
2. [Git 工作流规范](#2-git-工作流规范)
3. [任务分解与提交规则](#3-任务分解与提交规则)
4. [代码审查与测试规则](#4-代码审查与测试规则)
5. [文档同步规则](#5-文档同步规则)
6. [分支管理策略](#6-分支管理策略)
7. [两人协作公约](#7-两人协作公约)
8. [Commit Message 规范](#8-commit-message-规范)
9. [代码风格约定](#9-代码风格约定)
10. [文档标记规范](#10-文档标记规范)
11. [AI 行为检查清单](#11-ai-行为检查清单)
12. [违规处理](#12-违规处理)

---

## 1. 总则：AI 行为底线

### 1.1 三大基本原则

| # | 原则 | 含义 | 违反后果 |
|:-:|------|------|:--------:|
| 1 | **不破坏现有功能** | 任何改动不得破坏已有可用功能 | ⚠️ 回退 + 重写 |
| 2 | **不替人决策** | 涉及架构选型、API设计等决策时，给出方案让人类选择 | ⚠️ 标记需确认 |
| 3 | **不做未定义的事** | 超出当前任务清单范围的功能，必须先询问 | ⚠️ 拒绝执行 |

### 1.2 AI 的强制性行为

当 AI 被要求执行以下操作时，**必须**先暂停并列出对应的检查清单：

```
[AI暂停] 检测到需要执行的操作：
  ├─ 📝 创建新文件 → 检查：是否在任务清单中？是否和现有架构一致？
  ├─ 🔧 修改现有代码 → 检查：是否会影响共享模块？是否需要同步文档？
  ├─ 🗑 删除代码 → 检查：是否有其他引用？是否已废弃？
  └─ 🔀 分支操作 → 检查：是否遵守分支命名规范？是否需通知协作者？
```

### 1.3 每次 AI 会话启动时的强制流程

每次 AI 开始工作时，必须按以下顺序执行：

```
步骤 1: 📖 读取根目录 CLAUDE.md（项目总纲，确定你在帮谁）
步骤 2: 📖 读取 VIBE_CODING_RULES.md（本文件，了解约束规则）
步骤 3: 📖 读取 docs/DEVELOPMENT_LOG.md（跨 Session 进度与决策记录）
步骤 4: 📖 读取当前人员对应的 任务清单.md（docs/人员X任务清单.md）
步骤 5: 🔍 检查当前 git 分支（git branch --show-current）
步骤 6: 🔍 检查当前 git 状态（git status，确保不在冲突中）
步骤 7: 🏁 开始工作
```

---

## 2. Git 工作流规范

### 2.1 分支结构

```
main                    ← 稳定版本，随时可部署
├── develop             ← 开发主线（联调分支）
│   ├── feature/agent-*    ← 人员A：Agent模块功能分支
│   ├── feature/tools-*    ← 人员B：工具箱模块功能分支
│   └── fix/*              ← Bug修复分支
└── release/*            ← 发布分支（课设展示用）
```

### 2.2 分支命名规则

| 类型 | 格式 | 示例 |
|------|------|------|
| 功能分支 | `feature/{模块}-{描述}` | `feature/agent-chat` |
| Bug修复 | `fix/{模块}-{简述}` | `fix/agent-login-error` |
| 文档更新 | `docs/{内容}` | `docs/api-spec-update` |
| 联调分支 | `integrate/{功能}` | `integrate/agent-timer` |

### 2.3 分支生命周期

```
创建分支 → 开发 → 自测 → Review → 测试通过 → 合并到 develop → 删除分支
  ↑ 从develop拉出                  ↑ PR/MR               ↑ 合并后
```

### 2.4 双平台同步策略

本项目同时托管于 **Gitee**（主仓库，校内协作入口）和 **GitHub**（Vercel 部署入口），两个仓库内容**完全镜像**，不做差异化开发。

```
🔗 远程仓库配置
  origin  → https://gitee.com/E_D/aethel.git   (默认推送)
  github  → https://github.com/ED-Z-51/aethel.git (镜像同步)
```

**每次提交时，必须同时推送两个平台：**

```bash
# 方案一：分别推送（推荐，可分别处理认证问题）
git push origin master
git push github master

# 方案二：一次性推送（需先配置 remote，见下方备注）
git push --all && git push --tags
```

> 💡 **为什么不需要担心两个平台内容不一致？**
> 因为每次 push 都是同一份代码同时发往两个 remote，提交历史、分支、标签完全一致，不存在 "Gitee 严格、GitHub 混乱" 的情况。两个平台只是托管镜像，约束规则由项目的 `VIBE_CODING_RULES.md` 统一定义，不依赖平台侧策略。

**⚠️ 首次设置 GitHub remote：**
```bash
git remote add github https://github.com/ED-Z-51/aethel.git
```

---

## 3. 任务分解与提交规则

### 3.1 最小工作单元（Atomic Commit）定义

每个 commit 必须对应一个 **最小可工作的单元**。判断标准：

```
✅ 一个任务单元 = 满足以下所有条件：
  1. 能独立编译通过（不报错）
  2. 能独立测试（如果有测试）
  3. 不做两件不相关的事
  4. 提交信息清晰说明做了什么

❌ 反例：
  - "修改了登录 bug 顺便重构了聊天页面" → 拆成两个 commit
  - "写了一堆代码明天再提交" → 拆成多个小 commit
  - "提交所有改动" → 未审核就提交
```

### 3.2 任务分解示例（从任务清单到 Git Commit）

以「人员A - Sprint 1」为例的分解：

```
📋 任务清单条目：1.3 POST /api/auth/register - 用户注册

分解为最小工作单元：
  ├─ Commit 1: feat(auth): 创建 RegisterRequest DTO
  ├─ Commit 2: feat(auth): 创建 ApiResponse 通用响应类
  ├─ Commit 3: feat(auth): 创建 AuthController 骨架
  ├─ Commit 4: feat(auth): 实现 AuthService.register 逻辑
  ├─ Commit 5: feat(auth): 实现 PasswordEncoder 配置
  ├─ Commit 6: feat(auth): 编写 register 单元测试
  ├─ Commit 7: test: 运行测试并验证 register 接口通过
  └─ Commit 8: docs: 更新接口文档（标记 register 为 ✅ 已完成）
```

### 3.3 提交流程（必循）

```
开发完成一个最小单元
  → 1️⃣ 运行 TypeScript 编译检查（前端）或 Maven 编译（后端）
  → 2️⃣ 运行相关测试（如果有）
  → 3️⃣ 执行 git diff 审查自己的改动
  → 4️⃣ 编写 Commit Message（见第8节）
  → 5️⃣ git add → git commit
  → 6️⃣ 更新任务清单（将对应项标记为 ✅ 或 🟡）
  → 7️⃣ 如涉及动态文档更新（API/架构/依赖等） → 立即更新（见第5节）
  → 8️⃣ 如涉及约定性文档 → 向开发者提出修改建议（不改代码）
```

> 🔄 **动态文档**（README.md / 任务清单 / 接口文档 / .gitignore / CLAUDE.md）：
> 每个功能块完成后自动更新，无需等待讨论。
>
> 🏛️ **约定性文档**（需求/设计/规则/技术栈方案）：
> 仅限人类讨论确认后修改，AI只提建议不改内容。

---

## 4. 代码审查与测试规则

### 4.1 提交前的自审清单

每次提交前，必须逐项检查：

```markdown
[ ] 编译通过（mvn compile / npm run build 无报错）
[ ] 新增代码有类型定义（TypeScript）或参数校验（Java）
[ ] 异常分支有处理（try-catch / 错误响应）
[ ] 敏感信息没有硬编码（密码、API Key 等）
[ ] 没有遗留的 console.log / System.out.println
[ ] 符合本项目的代码风格（见第9节）
[ ] 没有破坏现有 API 契约
[ ] 共享模块（api.ts / types.ts）修改已通知协作者
```

### 4.2 测试标准

| 层级 | 要求 | 命令 |
|------|:----:|------|
| 编译检查 | ✅ **必须** | `mvn compile` / `npm run build` |
| 单元测试（Java） | ✅ 新增逻辑必须写 | `mvn test` |
| 前端类型检查 | ✅ **必须** | `npx tsc --noEmit` |
| API联调测试 | 🔄 每日联调时间做 | curl / Postman |

### 4.3 联调前的完整性检查

在每次联调（每日 14:00-16:00）之前，各自必须：

```
1. 确保所有 commit 已推送到远程
2. 确保自己负责的接口已通过 Postman/curl 测试
3. 确保接口文档已更新
4. 通知协作者有哪些接口可以联调了
```

---

## 5. 文档同步规则

### 5.1 文档分类

文档分为 **约定性文档** 和 **动态文档** 两类，更新规则完全不同：

| 类别 | 包含文档 | 更新规则 |
|:----:|----------|----------|
| 🏛️ **约定性文档** | `VIBE_CODING_RULES.md`、`需求规格说明书`、`软件设计文档`、`技术栈与敏捷开发方案.md` | **仅限人类开发者讨论确认后修改**，AI 不得自行变更。如有修改建议，向开发者提出，获批后再改 |
| 🔄 **动态文档** | `README.md`、`.gitignore`、`CLAUDE.md`（根目录）、`DEVELOPMENT_LOG.md`、`人员A/B任务清单.md`、`人员A/B接口文档.md`、`依赖配置文件(pom.xml/package.json)` | **每个功能块完成后自动更新**，无需等待讨论（前提：不违反约定性文档的约定） |

> **黄金法则**：约定性文档定义"做什么、为什么这样做"，动态文档记录"做到了什么、具体怎么做"。

### 5.2 动态文档的自动更新时机

**每个功能块（一组原子提交完成一个完整功能后）**，AI 必须自动执行以下文档更新：

| 完成的功能类型 | 需更新的动态文档 | 示例 |
|---------------|-----------------|------|
| 新增/修改 API | 对应 `人员A/B接口文档.md` | 标记接口为 ✅，补充请求/响应示例 |
| 完成任务清单条目 | 对应 `人员A/B任务清单.md` | 标记为 ✅，记录完成日期 |
| 引入新依赖 | `README.md` 技术栈表格 | 添加依赖名和版本 |
| 添加新文件/目录 | `CLAUDE.md` 项目结构图 | 更新目录树 |
| 修改 `.gitignore` | `.gitignore`（直接修改） | 添加新忽略规则 |
| **完成一个开发 Session** | `DEVELOPMENT_LOG.md` | **追加**本次会话的进度、决策、已知问题、联调状态，**不删除历史记录** |

### 5.3 约定性文档的修改流程

如需修改约定性文档，AI 必须走以下流程：

```
发现约定性文档需要修改
  → 🤖 AI 向开发者提出修改建议（说明原因 + 具体改动）
  → 👨‍💻 开发者讨论并决定是否修改
  → ✅ 获批后，AI 执行修改
  → ❌ 拒绝后，AI 记录但不得修改
  → 📝 修改后，在文件顶部版本号+1
```

### 5.4 触发文档更新的场景

**以下场景必须在改动代码的同一 commit 中（或紧接的 commit）更新文档：**

| 触发场景 | 需更新的文档 | 文档类别 | 示例 |
|----------|-------------|:--------:|------|
| 新增/修改 API 接口 | 🔄 `人员A/B接口文档.md` | 动态 | 新增一个参数、修改响应格式 |
| 完成任务清单条目 | 🔄 `人员A/B任务清单.md` | 动态 | 标记某项为 ✅ |
| 修改数据库表结构 | 🔄 `schema.sql` + 🏛️ 设计文档（讨论后） | 动态+约定 | 新增字段、修改类型 |
| 修改项目架构 | 🔄 `CLAUDE.md` + 🏛️ 设计文档（讨论后） | 动态+约定 | 新增模块、调整目录结构 |
| 新增依赖 | 🔄 `README.md` + 🔄 `pom.xml`/`package.json` | 动态 | 引入新库 |
| 需求变化 | 🏛️ `需求规格说明书`（**必须先讨论**） | 约定 | 功能范围调整 |
| 环境/构建配置变化 | 🔄 `.gitignore` | 动态 | 添加新的忽略规则 |
| **Session 完成/开始** | 🔄 **`DEVELOPMENT_LOG.md`**（追加） | **动态** | **每次 AI 会话结束前更新进度/决策/待办，下个会话开始先读** |
| 规则/流程变化 | 🏛️ `VIBE_CODING_RULES.md`（**必须先讨论**） | 约定 | 工作流调整 |

### 5.2 文档标记规范

所有文档中的任务和接口，必须使用以下标记表示状态：

| 标记 | 含义 | 使用场景 |
|:----:|------|----------|
| ✅ | **已完成** | 功能已实现并测试通过 |
| 🟡 | **进行中/部分完成** | 功能在开发中，部分接口可用 |
| ⏳ | **待开发** | 尚未开始的P1/P2功能 |
| 🔴 | **阻塞** | 因依赖未完成而阻塞 |
| 🚧 | **待联调** | 功能完成但尚未联调 |
| ❌ | **已废弃** | 不再需要的功能 |
| 📝 | **TODO** | 需要补充/完善的地方 |
| ⚠️ | **已知问题** | 存在已知 bug 或限制 |

> **文档中的未完成任务必须保留标记**，不得在未实现时删除标记。

### 5.3 示例：接口文档中的状态标记

```markdown
## 2. 规划Agent模块

### 2.1 POST /api/agent/chat - AI对话  ✅
_描述：与AI规划助手进行对话_
_状态：已实现，已联调通过_

### 2.2 POST /api/agent/generate-plan - 生成规划  🟡
_描述：根据用户输入生成长期规划_
_状态：后端已完成，前端未联调_

### 2.3 GET /api/plans/current - 获取当前规划  ⏳
_描述：获取用户的当前活跃规划_
_状态：尚未开发_
```

---

## 6. 分支管理策略

### 6.1 分支创建与任务绑定

每个任务对应一个独立分支，命名规则见 [2.2 分支命名规则](#22-分支命名规则)。

```
人员A创建分支：
  git checkout -b feature/agent-auth       ← 认证模块任务
  git checkout -b feature/agent-chat       ← 对话功能任务
  git checkout -b feature/agent-plan       ← 规划生成任务

人员B创建分支：
  git checkout -b feature/tools-timer      ← 番茄钟任务
  git checkout -b feature/tools-dashboard  ← 看板任务
  git checkout -b feature/tools-todo       ← Todo任务
```

### 6.2 合并策略

| 合并方向 | 策略 | 操作人 |
|----------|------|--------|
| `feature/*` → `develop` | Squash merge（压缩为1个commit） | 功能开发者 |
| `develop` → `main` | Merge commit（保留所有历史） | 两人确认后 |
| `fix/*` → `develop` | Fast-forward merge | Bug修复者 |

### 6.3 合并前的Checklist

```
[ ] 代码已 Review（AI 自审或人类互审）
[ ] 编译通过
[ ] 测试通过
[ ] 文档已同步
[ ] 没有和 develop 的冲突（git merge develop 试运行）
[ ] 告知协作者即将合并
```

### 6.4 多人协作时的分支同步

```bash
# 每天开始工作时：
git checkout develop
git pull origin develop          # 拉取最新联调分支
git checkout -b feature/xxx      # 创建新功能分支

# 开发过程中需要同步：
git fetch origin
git rebase origin/develop        # 用 rebase 保持历史线性

# 功能完成后：
git checkout develop
git pull origin develop
git merge --squash feature/xxx   # squash 合并
git branch -d feature/xxx        # 删除本地分支
git push origin develop          # 推送
```

---

## 7. 两人协作公约

### 7.1 共享模块修改规则

以下文件为 **共享模块**，任何修改前必须通知对方：

| 文件 | 说明 |
|------|------|
| `frontend/lib/api.ts` | API调用封装 - 修改前口头确认 |
| `frontend/lib/types.ts` | 类型定义 - 修改前口头确认 |
| `frontend/src/lib/store.ts` | 全局状态 - 修改前口头确认 |
| `backend/src/main/java/com/aethel/entity/User.java` | 用户实体 - 人员A维护 |
| 数据库 `users` 表 | 用户表 - 人员A维护 |

### 7.2 接口联调规范

```
联调流程：
  1️⃣ 人员A实现接口 → 标记为 🚧 待联调
  2️⃣ 人员A通知人员B："接口 xxx 可以联调了"
  3️⃣ 人员B调用接口验证
  4️⃣ 验证通过 → 双方都标记为 ✅
  5️⃣ 验证失败 → 记录问题，修复后重新联调
```

### 7.3 每日 Vibe Coding 联调议程

```
14:00 - 14:15  同步各自进度（已完成/进行中/阻塞）
14:15 - 15:00  联调接口（A调B的，B调A的）
15:00 - 15:30  解决联调中发现的问题
15:30 - 16:00  Code Review + 合并分支
```

---

## 8. Commit Message 规范

### 8.1 格式

```
<type>(<scope>): <subject>

<body> (可选)

<footer> (可选)
```

### 8.2 Type 类型

| Type | 含义 | 示例 |
|------|------|------|
| `feat` | 新功能 | `feat(auth): 实现用户注册接口` |
| `fix` | Bug修复 | `fix(chat): 修复对话历史不显示的问题` |
| `docs` | 文档更新 | `docs(api): 更新register接口文档` |
| `style` | 代码格式 | `style: 调整缩进和空格` |
| `refactor` | 重构 | `refactor(auth): 抽取JWT验证为公共方法` |
| `test` | 测试 | `test(auth): 添加注册接口单元测试` |
| `chore` | 构建/工具 | `chore: 添加.gitignore` |
| `sync` | 同步 | `sync: 合并develop分支` |

### 8.3 示例

```bash
# 好示例
git commit -m "feat(auth): 实现POST /api/auth/register接口

- 创建 RegisterRequest DTO 含参数校验
- 实现 AuthService.register 业务逻辑
- 配置 PasswordEncoder
- 添加用户名唯一性检查"

git commit -m "docs(api): 标记register接口为✅已完成"

git commit -m "fix(chat): 修复token过期后未跳转登录页

- 在 api.ts 中添加 401 拦截
- 跳转前清除本地存储的 token"

# 坏示例（禁止）
git commit -m "update"           # ❌ 无意义
git commit -m "fix bug"          # ❌ 太模糊
git commit -m "一堆改动"          # ❌ 无结构
git commit -m "wip"              # ❌ 未完成就提交（除非是临时的 checkpoint）
```

---

## 9. 代码风格约定

### 9.1 通用规则

| 规则 | 后端 (Java) | 前端 (TypeScript/React) |
|------|-------------|------------------------|
| 缩进 | 4空格 | 2空格 |
| 命名 | camelCase（方法/变量）, PascalCase（类） | camelCase（变量/函数）, PascalCase（组件/类型） |
| 分号 | 必须 | 推荐使用 |
| 引号 | 双引号 | 单引号 |
| 最大行宽 | 120字符 | 100字符 |
| 空行分隔 | 方法之间空1行 | 组件之间空1行 |

### 9.2 后端额外规则

```java
// 1. Controller 只做参数校验和路由转发
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;  // 通过构造器注入（@RequiredArgsConstructor）
    
    @PostMapping("/register")
    public ApiResponse<?> register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);  // Controller 不得包含业务逻辑
    }
}

// 2. Service 层实现业务逻辑
@Service
public class AuthService {
    public ApiResponse<?> register(RegisterRequest request) {
        // 业务逻辑在这里
    }
}

// 3. 所有 API 响应使用统一的 ApiResponse 包装

// 4. DTO 必须包含参数校验注解
public class RegisterRequest {
    @NotBlank
    @Size(min = 3, max = 20)
    private String username;
}
```

### 9.3 前端额外规则

```typescript
// 1. 使用 'use client' 标记客户端组件
'use client';

// 2. 组件使用函数式 + TypeScript
export default function LoginPage() {
  // ...
}

// 3. API 调用统一通过 api.ts
import { api } from '@/lib/api';

// 4. 状态管理统一通过 store.ts
import { useUserStore } from '@/lib/store';

// 5. 不要直接使用 fetch，使用 api.ts 的封装
```

### 9.4 禁止的行为

```markdown
❌ 禁止 hardcode API Key / 密钥 / 密码
❌ 禁止提交 node_modules / target 等构建产物
❌ 禁止在 Controller 中写业务逻辑
❌ 禁止直接修改共享模块（api.ts / types.ts）而不通知协作者
❌ 禁止在未测试的情况下合并分支
❌ 禁止提交带有 FIXME / TODO 标记的代码（除非在文档中已记录）
```

---

## 10. 文档标记规范

### 10.1 任务清单中的状态标记

```markdown
### Sprint 1 (Day 1-2): 基础搭建 + 用户模块 (7h)

#### 已完成 ✅
- [x] 1.1 项目初始化 ✅（2026-06-04 完成）

#### 进行中 🟡
- [ ] 1.3 POST /api/auth/register - 用户注册 🟡
  - [x] RegisterRequest DTO ✅
  - [x] AuthController 骨架 ✅
  - [ ] AuthService 实现
  - [ ] 单元测试

#### 待开发 ⏳
- [ ] 1.4 POST /api/auth/login - 用户登录 ⏳

#### 阻塞 🔴
- [ ] 2.1 大模型API集成 🔴（等待API Key配置）
```

### 10.2 代码中的标记

```typescript
// TODO: 需要补充错误处理
// FIXME: 这里可能导致内存泄漏
// HACK: 临时方案，后续需重构
// REVIEW: 这里需要确认业务逻辑是否正确
```

> ⚠️ **重要**：代码中的 `TODO` / `FIXME` / `HACK` 标记必须在文档中对应记录原因。

---

## 11. AI 行为检查清单

### 11.1 AI 开始编码前的自查

```
□ 1. 我是否已阅读 CLAUDE.md、VIBE_CODING_RULES.md 和 DEVELOPMENT_LOG.md？
□ 2. 我是否知道当前用户在哪个分支工作？
□ 3. 我是否理解当前要完成的最小工作单元是什么？
□ 4. 这个改动是否在任务清单中？
□ 5. 如果是共享模块改动，是否需要通知协作者？
□ 6. 如果需要新增API/修改架构，是否需要同步更新文档？
□ 7. 如果是新 Session，是否已阅读 DEVELOPMENT_LOG.md 了解跨 Session 进度？
```

### 11.2 AI 提交前的自查

```
□ 1. 代码是否能编译通过？
□ 2. 是否运行了相关测试？
□ 3. 代码是否符合项目风格约定？
□ 4. 是否有添加必要的异常处理？
□ 5. 是否有暴露敏感信息？
□ 6. Commit Message 是否符合规范？
□ 7. 是否更新了对应的任务清单标记？
□ 8. 如果涉及 API/架构变更，是否同步更新了文档？
□ 9. 如果 Session 即将结束，是否已更新 DEVELOPMENT_LOG.md 的本次记录？
```

---

## 12. 违规处理

| 违规行为 | 处理方式 |
|----------|----------|
| 提交未编译通过的代码 | AI 必须回退并修复 |
| 提交未测试的代码 | AI 需补充测试后重新提交 |
| 未更新文档就提交 | AI 需补交 docs 类型 commit |
| 破坏共享模块未通知 | 回退 + 通知协作者 |
| 忽略本规范 | AI 必须暂停并重新读取本文件 |
| 重复违规 | 项目负责人介入审查 |

---

## 附录

### A. 常用命令速查

```bash
# Git 常用操作
git status                          # 查看当前状态
git log --oneline --graph           # 查看提交历史
git branch --show-current           # 查看当前分支
git diff --staged                   # 查看暂存区改动

# 编译检查
cd frontend && npx tsc --noEmit     # TypeScript类型检查
cd backend && mvn compile           # Java编译检查
cd frontend && npm run build        # 前端构建
cd backend && mvn test              # 后端测试

# 提交
git add <file>                      # 添加文件
git commit -m "feat(auth): ..."     # 提交
git push origin <branch>            # 推送
```

### B. .gitignore 补充规则

确保 `.gitignore` 已包含：
```
.claude/          # Claude Code 本地数据
node_modules/     # 前端依赖
target/           # Maven 构建产物
.next/            # Next.js 构建缓存
.env*             # 环境变量文件（不含 .env.example）
*.log             # 日志文件
```

### C. 一周开发节奏速查表

```
┌─────────┬───────────────┬──────────────┬──────────────────┐
│  时间   │    人员A      │    人员B     │      协作        │
├─────────┼───────────────┼──────────────┼──────────────────┤
│ Day 1   │ 项目初始化    │ 首页/导航    │ 一起初始化 + Git │
│         │ 用户认证      │ 组件框架     │ 建立分支策略     │
├─────────┼───────────────┼──────────────┼──────────────────┤
│ Day 2   │ AI对话        │ 番茄钟后端   │ 14:00 联调对话   │
│         │ 规划生成      │ Event分析    │ 合并feature分支  │
├─────────┼───────────────┼──────────────┼──────────────────┤
│ Day 3   │ 规划展示      │ 番茄钟前端   │ 14:00 联调规划   │
│         │ 记忆系统      │ 看板数据     │ 合并develop      │
├─────────┼───────────────┼──────────────┼──────────────────┤
│ Day 4   │ 规划调整      │ Todo功能     │ 14:00 完整联调   │
│         │ 优化          │ 页面美化     │ Bug修复          │
├─────────┼───────────────┼──────────────┼──────────────────┤
│ Day 5-7 │ 整体测试      │ 整体测试     │ 展示准备         │
│         │ 部署          │ 部署         │ 练习演示         │
└─────────┴───────────────┴──────────────┴──────────────────┘
```

---

> **最后提醒**: 规范的目的是让协作更高效，而不是束缚创造力。
> 如果发现规范有需要改进的地方，请和协作者商议后更新本文档，并在文档顶部更新版本号。

---

*本文件由 AI 辅助生成，请根据实际项目情况进行调整。*
