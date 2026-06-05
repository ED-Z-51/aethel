# 人员A任务清单 - 规划Agent模块

**负责人**：人员A
**负责模块**：规划Agent（前后端）
**预计工作量**：15小时（独立）+ 4小时（协作）

---

> 📌 **项目现状（2026-06-05）**
> 
> **人员B已完成（`origin/devLsj` 分支）：**
> - ✅ 后端全套框架（pom.xml / 入口 / 配置 / 安全 / JWT）
> - ✅ Auth模块（register + login + JWT + SecurityConfig + CORS）
> - ✅ Timer模块（开始/暂停/恢复/完成 + 前端对接）
> - ✅ Stats模块（摘要统计 + 时间线）
> - ✅ Todo模块（完整CRUD + 前端对接）
> - ✅ 数据库全部建表（users / plans / timers / pomodoro_records / todos）
> - ✅ 前端 api.ts（统一API封装 + Token管理 + 字段自动转换）
> - ✅ 前端 store.ts（ThemeStore + UserStore）
> - ✅ 前端 timer / todos / home 页面已对接真实API
> 
> **你需要做的：**
> - 🔴 后端：AgentController + PlanningController + 记忆 + 仪表盘/报告/日历
> - 🔴 前端：auth 登录页 + 规划/对话/报告/日历对接真实API
> 
> **合并计划：** 先合并 `origin/devLsj` → `develop`，然后基于 `develop` 开 `feature/agent-planning` 分支开发

**实际路由映射（任务清单代码示例中的路径 vs 实际项目）：**

| 任务清单中的路径 | 实际项目路径 | 状态 |
|---------------|------------|:----:|
| `/agent/chat` | `/chat` | ✅ Mock |
| `/agent/plan/initial` | `/planning`（冷启动集成在此） | ✅ Mock |
| `/agent/plan` | `/planning`（展示在此） | ✅ Mock |
| `/auth/login`, `/auth/register` | `/auth/login`, `/auth/register` | ✅ |
| `/reports` | `/reports` | ✅ Mock |
| `/calendar` | `/calendar` | ✅ Mock |

---

## Sprint 1：基础搭建 + 用户模块（7小时）

### 后端任务

#### 1.1 项目初始化
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**任务内容**：
```bash
# 1. 创建Spring Boot项目
# 访问 https://start.spring.io/
# 选择：
#   - Project: Maven
#   - Language: Java
#   - Spring Boot: 3.2.x
#   - Java: 17
#   - Dependencies:
#     * Spring Web
#     * Spring Security
#     * MyBatis Plus
#     * PostgreSQL Driver
#     * Validation
#     * Lombok
#     * springdoc-openapi-starter-webmvc-ui

# 2. 解压项目后，添加依赖到pom.xml
# OkHttp（调用大模型API）
# JWT支持（jjwt）
```

**pom.xml依赖**：
```xml
<dependencies>
    <!-- Spring Boot -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
        <groupId>com.baomidou</groupId>
        <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        <version>3.5.5</version>
    </dependency>
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
    </dependency>

    <!-- OkHttp -->
    <dependency>
        <groupId>com.squareup.okhttp3</groupId>
        <artifactId>okhttp</artifactId>
        <version>4.12.0</version>
    </dependency>

    <!-- JWT -->
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-api</artifactId>
        <version>0.12.3</version>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-impl</artifactId>
        <version>0.12.3</version>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-jackson</artifactId>
        <version>0.12.3</version>
        <scope>runtime</scope>
    </dependency>

    <!-- 其他 -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <optional>true</optional>
    </dependency>
</dependencies>
```

**验收标准**：
- [ ] 能运行 `mvn spring-boot:run` 启动应用
- [ ] 能访问 `http://localhost:8080/swagger-ui.html` 看到API文档
- [ ] 能访问 `http://localhost:8080/v3/api-docs` 获取API文档JSON

---

#### 1.2 数据库Schema设计
**优先级**：P0 | **预计时间**：1小时 | **依赖**：项目初始化

**任务内容**：

创建 `src/main/java/com/aethel/entity/User.java`：
```java
package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("users")
public class User {
    @TableId(type = IdType.ASSIGN_UUID)
    private String userId;
    private String username;
    private String passwordHash;
    private String email;
    private LocalDateTime createdAt;
}
```

创建 `src/main/java/com/aethel/entity/Plan.java`：
```java
package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("plans")
public class Plan {
    @TableId(type = IdType.ASSIGN_UUID)
    private String planId;
    private String userId;
    private String goal;
    private String status; // active, paused, completed
    private String phases; // JSON格式存储
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

创建 `src/main/resources/db/schema.sql`：
```sql
CREATE TABLE IF NOT EXISTS users (
    user_id VARCHAR(36) PRIMARY KEY,
    username VARCHAR(20) UNIQUE NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    email VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS plans (
    plan_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    goal VARCHAR(500) NOT NULL,
    status VARCHAR(20) DEFAULT 'active',
    phases TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);
```

**验收标准**：
- [ ] 能连接PostgreSQL数据库
- [ ] 执行schema.sql创建表成功
- [ ] 表结构正确

---

#### 1.3 POST /api/auth/register - 用户注册
**优先级**：P0 | **预计时间**：1.5小时 | **依赖**：Schema设计

**任务内容**：

创建 `src/main/java/com/aethel/dto/request/RegisterRequest.java`：
```java
package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank
    @Size(min = 3, max = 20)
    private String username;

    @NotBlank
    @Size(min = 6, max = 20)
    private String password;

    private String email;
}
```

创建 `src/main/java/com/aethel/dto/response/ApiResponse.java`：
```java
package com.aethel.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private Integer code;
    private String message;
    private T data;

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(400, message, null);
    }
}
```

创建 `src/main/java/com/aethel/controller/AuthController.java`：
```java
package com.aethel.controller;

import com.aethel.dto.request.LoginRequest;
import com.aethel.dto.request.RegisterRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "认证", description = "用户认证相关接口")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "用户注册")
    @PostMapping("/register")
    public ApiResponse<?> register(@RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "用户登录")
    @PostMapping("/login")
    public ApiResponse<?> login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
```

创建 `src/main/java/com/aethel/service/AuthService.java`：
```java
package com.aethel.service;

import com.aethel.dto.request.LoginRequest;
import com.aethel.dto.request.RegisterRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.User;
import com.aethel.mapper.UserMapper;
import com.aethel.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public ApiResponse<?> register(RegisterRequest request) {
        // 检查用户名是否存在
        if (userMapper.existsByUsername(request.getUsername())) {
            return ApiResponse.error("用户名已存在");
        }

        // 创建用户
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setCreatedAt(java.time.LocalDateTime.now());

        userMapper.insert(user);

        return ApiResponse.success(Map.of("user_id", user.getUserId(), "username", user.getUsername()));
    }

    public ApiResponse<?> login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername());
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            return ApiResponse.error("用户名或密码错误");
        }

        String token = jwtUtil.generateToken(user.getUserId());

        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", Map.of("user_id", user.getUserId(), "username", user.getUsername()));

        return ApiResponse.success(data);
    }
}
```

**验收标准**：
- [ ] 能成功注册新用户
- [ ] 用户名重复时返回400错误
- [ ] 密码正确hash存储

---

#### 1.4 POST /api/auth/login - 用户登录
**优先级**：P0 | **预计时间**：1.5小时 | **依赖**：register

**任务内容**：

已在AuthService中实现login方法。

**验收标准**：
- [ ] 能正确登录并返回token
- [ ] 密码错误返回401
- [ ] token有效期能正确设置

---

### 前端任务

#### 1.5 登录页面
**优先级**：P0 | **预计时间**：1小时 | **依赖**：login接口

**当前状态**：✅ 已完成 — 登录/注册页面已创建，路由守卫已接入，api.ts 重定向已配置

**任务内容**：

创建 `frontend/src/app/auth/login/page.tsx`：
```tsx
'use client';

import { useState } from 'react';
// ...
```tsx
'use client';

import { useState } from 'react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';

export default function LoginPage() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');

  const handleLogin = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password })
      });
      const data = await res.json();
      if (data.code === 200) {
        localStorage.setItem('token', data.data.token);
        localStorage.setItem('user', JSON.stringify(data.data.user));
        window.location.href = '/';
      } else {
        alert(data.message);
      }
    } catch (error) {
      alert('登录失败');
    }
  };

  return (
    <div className="flex items-center justify-center min-h-screen bg-gray-50">
      <Card className="w-96">
        <CardHeader>
          <CardTitle>登录 - 以太伙伴</CardTitle>
        </CardHeader>
        <CardContent className="space-y-4">
          <Input
            placeholder="用户名"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
          />
          <Input
            placeholder="密码"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          <Button onClick={handleLogin} className="w-full">登录</Button>
        </CardContent>
      </Card>
    </div>
  );
}
```

**验收标准**：
- [ ] 能输入用户名密码
- [ ] 点击登录能调用接口
- [ ] 登录成功后跳转首页

---

#### 1.6 全局状态管理
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**当前状态**：🟡 部分完成 — `frontend/src/lib/store.ts` 已存在，但仅有 ThemeStore（主题切换），缺少 UserStore（用户认证状态）

**待完善**：在现有 `store.ts` 中添加 UserStore：

```typescript
// 需添加到现有 frontend/src/lib/store.ts
interface UserStore {
  user: { user_id: string; username: string } | null;
  token: string | null;
  setUser: (user: any, token: string) => void;
  logout: () => void;
}

export const useUserStore = create<UserStore>((set) => ({
  user: typeof window !== 'undefined' ? JSON.parse(localStorage.getItem('user') || 'null') : null,
  token: typeof window !== 'undefined' ? localStorage.getItem('token') : null,
  setUser: (user, token) => {
    localStorage.setItem('user', JSON.stringify(user));
    localStorage.setItem('token', token);
    set({ user, token });
  },
  logout: () => {
    localStorage.removeItem('user');
    localStorage.removeItem('token');
    set({ user: null, token: null });
  },
}));
```

**验收标准**：
- [ ] 能设置和获取用户信息
- [ ] 能退出登录

---

### Sprint 1 小结

- [x] 项目初始化完成 ✅（人员B已完成全套Spring Boot搭建）
- [x] 用户认证功能完成 ✅（人员B已完成 register + login + JWT）
- [x] 前端能登录并跳转 ✅（AgentB已完成登录/注册页 + 路由守卫 + AuthInitializer）
- [x] 前端页面UI已搭建 ✅（10个页面 + Mock数据）
- [x] types.ts 类型定义 ✅
- [x] store.ts UserStore ✅（人员B已补充）
- [x] api.ts 统一封装 ✅（人员B已完成272行封装）

---

## Sprint 2：规划Agent核心（10.5小时）

### 后端任务

#### 2.1 大模型API集成
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**任务内容**：

创建 `src/main/java/com/aethel/service/LLMService.java`：
```java
package com.aethel.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class LLMService {

    @Value("${deepseek.api.key}")
    private String apiKey;

    @Value("${deepseek.api.url}")
    private String apiUrl;

    private final OkHttpClient client = new OkHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String chat(String message) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", message));

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "deepseek-chat");
        requestBody.put("messages", messages);

        RequestBody body = RequestBody.create(
            MediaType.parse("application/json"),
            objectMapper.writeValueAsString(requestBody)
        );

        Request request = new Request.Builder()
            .url(apiUrl)
            .addHeader("Authorization", "Bearer " + apiKey)
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("API调用失败: " + response);
            }

            JsonNode jsonNode = objectMapper.readTree(response.body().string());
            return jsonNode.path("choices").path(0).path("message").path("content").asText();
        }
    }
}
```

创建 `src/main/resources/application.yml`：
```yaml
server:
  port: 8080

spring:
  application:
    name: aethel

  datasource:
    url: jdbc:postgresql://localhost:5432/aethel
    username: postgres
    password: postgres

mybatis-plus:
  configuration:
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl

deepseek:
  api:
    key: ${DEEPSEEK_API_KEY}
    url: https://api.deepseek.com/v1/chat/completions

jwt:
  secret: ${JWT_SECRET:aethel-secret-key-for-jwt-token}
  expiration: 604800000 # 7天
```

**验收标准**：
- [ ] 能调用DeepSeek API
- [ ] 能获取回复

---

#### 2.2 POST /api/agent/chat - AI对话
**优先级**：P0 | **预计时间**：2小时 | **依赖**：大模型集成

**任务内容**：

创建 `src/main/java/com/aethel/controller/AgentController.java`：
```java
package com.aethel.controller;

import com.aethel.dto.request.ChatRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.service.LLMService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

@Tag(name = "规划Agent", description = "AI规划助手相关接口")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentController {

    private final LLMService llmService;

    @Operation(summary = "AI对话")
    @PostMapping("/chat")
    public ApiResponse<?> chat(@RequestBody ChatRequest request) {
        try {
            String reply = llmService.chat(request.getMessage());
            return ApiResponse.success(Map.of("reply", reply, "is_suggestion", false));
        } catch (IOException e) {
            return ApiResponse.error("AI服务暂时不可用");
        }
    }
}
```

创建 `src/main/java/com/aethel/dto/request/ChatRequest.java`：
```java
package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChatRequest {
    @NotBlank
    private String message;
}
```

**验收标准**：
- [ ] 能发送消息并获取AI回复
- [ ] 响应时间<3秒

---

#### 2.3 POST /api/agent/generate-plan - 生成规划
**优先级**：P0 | **预计时间**：2小时 | **依赖**：chat接口

**任务内容**：

创建 `src/main/java/com/aethel/dto/request/GeneratePlanRequest.java`：
```java
package com.aethel.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class GeneratePlanRequest {
    @NotBlank
    private String goal;

    @Min(1)
    private Integer durationWeeks;

    @Min(1)
    private Integer dailyHours;

    private String currentLevel;
}
```

在AgentController中添加：
```java
@Operation(summary = "生成规划")
@PostMapping("/generate-plan")
public ApiResponse<?> generatePlan(@RequestBody GeneratePlanRequest request) {
    try {
        String prompt = String.format("""
            目标：%s
            周期：%d周
            每天：%d小时

            请生成一个JSON格式的规划，包含阶段划分和具体任务。
            返回格式示例：
            {
                "phases": [
                    {
                        "phase_id": "uuid",
                        "name": "第一阶段",
                        "week_start": 1,
                        "week_end": 4,
                        "description": "描述",
                        "tasks": [
                            {
                                "task_id": "uuid",
                                "title": "任务标题",
                                "type": "daily",
                                "estimated_minutes": 30
                            }
                        ]
                    }
                ]
            }
            """, request.getGoal(), request.getDurationWeeks(), request.getDailyHours());

        String response = llmService.chat(prompt);
        // 解析JSON并存储到数据库
        return ApiResponse.success(Map.of("plan_id", "uuid", "phases", response));
    } catch (IOException e) {
        return ApiResponse.error("生成规划失败");
    }
}
```

**验收标准**：
- [ ] 能根据用户输入生成规划
- [ ] 规划格式符合预期

---

#### 2.4 GET /api/plans/current - 获取当前规划
**优先级**：P0 | **预计时间**：1小时 | **依赖**：generate-plan

**任务内容**：

创建 `src/main/java/com/aethel/controller/PlanningController.java`：
```java
package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.PlanningService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "规划", description = "规划相关接口")
@RestController
@RequestMapping("/api/plans")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PlanningController {

    private final PlanningService planningService;

    @Operation(summary = "获取当前规划")
    @GetMapping("/current")
    public ApiResponse<?> getCurrentPlan() {
        return planningService.getCurrentPlan();
    }
}
```

**验收标准**：
- [ ] 能获取当前规划的完整信息
- [ ] 无规划时返回404

---

### 前端任务

#### 2.5 对话界面
**优先级**：P0 | **预计时间**：2小时 | **依赖**：chat接口

**当前状态**：✅ 页面已存在（`frontend/src/app/chat/page.tsx`），当前使用 Mock 数据
**后续工作**：对接 `POST /api/agent/chat` 接口，替换 Mock 数据

> ⚠️ **注意**：实际路由为 `/chat`（非 `/agent/chat`），组件已可用

**验收标准**：
- [ ] 能显示消息流
- [ ] 能发送消息并接收回复

---

#### 2.6 规划输入页面
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**当前状态**：✅ 页面已存在（`frontend/src/app/planning/page.tsx`），含冷启动+展示，当前使用 Mock 数据
**后续工作**：对接 `POST /api/agent/generate-plan` + `GET /api/plans/current` 接口

> ⚠️ **注意**：实际路由为 `/planning`（非 `/agent/plan/initial`），冷启动引导组件 `onboarding-flow.tsx` 已存在

**验收标准**：
- [ ] 能输入目标、周期、时间
- [ ] 能提交并调用生成接口

---

#### 2.7 规划展示页面
**优先级**：P0 | **预计时间**：1.5小时 | **依赖**：current接口

**当前状态**：✅ 页面已存在（`frontend/src/app/planning/page.tsx`），含阶段卡片+任务列表UI，当前使用 Mock 数据
**后续工作**：对接 `GET /api/plans/current` 接口替换 Mock 数据

> ⚠️ **注意**：实际路由为 `/planning`（非 `/agent/plan`），与规划输入共用同一页面。规划组件 `adjust-confirm-card.tsx` 也已存在

**验收标准**：
- [ ] 能展示规划的目标和阶段
- [ ] 能展示具体任务列表

---

### Sprint 2 小结

- [ ] AI对话功能完成（后端待开发，前端页面已就绪 ✅）
- [ ] 规划生成功能完成（后端待开发，前端页面已就绪 ✅）
- [ ] 规划展示页面完成（前端页面已就绪 ✅）
- [ ] 前后端联调（待后端开发完成后进行）

---

## Sprint 3：记忆与调整（5小时，P1功能）

### 后端任务

#### 3.1 GET /api/memory/recent - 获取最近对话
**优先级**：P1 | **预计时间**：1小时 | **依赖**：无

**验收标准**：
- [ ] 能获取最近的对话记录
- [ ] 格式符合预期

---

#### 3.2 POST /api/plans/adjust - 请求调整规划
**优先级**：P1 | **预计时间**：1.5小时 | **依赖**：current接口

**注意**：响应需含 intention 字段（tag/question/details），供前端意图确认卡片使用。

**验收标准**：
- [ ] 能生成调整建议（含 intention）
- [ ] 建议格式合理

---

#### 3.3 POST /api/plans/adjust/accept - 采纳调整
**优先级**：P1 | **预计时间**：0.5小时 | **依赖**：adjust接口

**验收标准**：
- [ ] 能采纳调整建议
- [ ] 规划正确更新

---

#### 3.4 POST /api/plans/adjust/intention - 反馈调整意图（新增）
**优先级**：P1 | **预计时间**：0.5小时 | **依赖**：adjust接口

**验收标准**：
- [ ] 能记录用户对意图推测的确认/修正

---

#### 3.5 POST /api/plans/adjust/reject - 忽略调整建议（新增）
**优先级**：P1 | **预计时间**：0.5小时 | **依赖**：adjust接口

**验收标准**：
- [ ] 能正确忽略调整建议

---

#### 3.6 GET /api/dashboard/metrics - 仪表盘数据（新增）
**优先级**：P1 | **预计时间**：1小时 | **依赖**：current + todo + timer

**验收标准**：
- [ ] 返回 today_tasks / completion_rate / focus_minutes / weekly_trend / phase_progress / recent_adjustments

---

#### 3.7 GET /api/reports/daily - 获取日报（新增）
**优先级**：P1 | **预计时间**：1小时 | **依赖**：adjust + stats

**验收标准**：
- [ ] 返回 stats / ai_insights / adjustment_patterns / suggestions

---

#### 3.8 GET /api/calendar/phases - 获取日历阶段数据（新增）
**优先级**：P1 | **预计时间**：0.5小时 | **依赖**：current

**验收标准**：
- [ ] 返回 phases / milestones / daily_tasks

---

### 前端任务

#### 3.9 规划调整页面（含意图确认卡片）
**优先级**：P1 | **预计时间**：1小时 | **依赖**：adjust接口

**当前状态**：🟡 组件 `adjust-confirm-card.tsx` 已存在，但尚未对接 `POST /api/plans/adjust` 等接口

> ⚠️ **注意**：调整功能集成在 `/planning` 页面中，非独立页面

**验收标准**：
- [ ] 能输入调整原因并展示AI意图推测
- [ ] 能确认/修正意图推测

---

#### 3.10 对话历史展示
**优先级**：P1 | **预计时间**：0.5小时 | **依赖**：memory接口

**当前状态**：⏳ 页面 `/chat` 已存在，当前使用本地 state 管理消息，未对接 `/api/memory/recent`

**验收标准**：
- [ ] 能在对话页展示历史

---

### Sprint 3 小结

- [ ] 记忆功能完成（后端 + 前端对接待完成）
- [ ] 规划调整+意图反馈闭环完成（后端待开发，前端 `adjust-confirm-card.tsx` 已就绪 🟡）
- [ ] 仪表盘/报告/日历阶段接口完成（后端待开发，前端页面已就绪 ✅）

---

## 协作任务（8小时）

| 任务 | 预计时间 | 说明 |
|------|----------|------|
| 项目初始化 | 1h | Day 1上午，两人一起 |
| API联调 | 3h | 每日vibe coding时间 |
| Bug修复 | 2h | Day 4-5 |
| 部署上线 | 1h | Day 5 |
| 展示准备 | 1h | Day 6-7 |

---

## 最终检查清单

- [ ] 所有P0功能完成
- [ ] 与人员B的接口能正常联调
- [ ] 前端页面能正常跳转（10个页面UI已就绪 ✅）
- [ ] 无阻塞性bug
- [ ] 演示流程能跑通