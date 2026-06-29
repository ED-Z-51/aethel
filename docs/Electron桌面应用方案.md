# 《以太伙伴 Aethel》Electron 桌面应用实现方案

> 创建日期：2026-06-29 | 版本：v1.0
> 目标：将现有 Vue 3 + Spring Boot 项目包装为独立的 Windows 桌面应用

---

## 一、最终效果

用户拿到的是一个 **Aethel Setup.exe**（约 150MB），双击安装后：
1. 桌面出现 Aethel 图标
2. 双击图标 → 自动启动后端 + 弹出独立窗口
3. 所有功能（AI 对话、番茄钟、日历、Todo、报告）**完全不变**
4. 关闭窗口 → 后端自动停止，无残留进程

---

## 二、技术路线

┌──────────────────────────────────────────┐
│              Electron App                 │
│  ┌────────────────────────────────────┐   │
│  │  Chromium 窗口（渲染 Vue 前端）      │   │
│  │  - 菜单栏、图标、任务栏固定          │   │
│  │  - 完全离线可用（无需浏览器）         │   │
│  └────────────────────────────────────┘   │
│                  │ HTTP localhost:8080     │
│                  ▼                         │
│  ┌────────────────────────────────────┐   │
│  │  Spring Boot 后端（内嵌 jar）        │   │
│  │  - 启动时自动 spawning               │   │
│  │  - 关闭窗口时自动 kill               │   │
│  │  - 前端静态文件也在 jar 内            │   │
│  └────────────────────────────────────┘   │
│                  │                         │
│                  ▼                         │
│  ┌────────────────────────────────────┐   │
│  │  数据库（内嵌 H2）                  │   │
│  │  - 数据存在用户目录下                │   │
│  │  - 不依赖 MySQL/PostgreSQL          │   │
│  └────────────────────────────────────┘   │
└──────────────────────────────────────────┘

---

## 三、实施步骤（共 4 步）

### 第 1 步：Vue 构建产物合入 Spring Boot（前后端合一）

**目的**：不再需要分别启动前后端，启动后端后浏览器访问 8080 就能用全部功能。

**操作**：
1. Vue 项目 
pm run build，产物在 rontend-vue/dist/
2. 把 dist/ 内容复制到 ackend/src/main/resources/static/
3. 配置 Spring Boot 自动路由到 index.html

**改动文件**：
- rontend-vue/vite.config.js — 修改 base 为相对路径
- ackend/src/main/resources/application.yml — 无变动（Spring Boot 自动服务 static）

**验证**：
`ash
cd backend && mvn spring-boot:run
# 浏览器打开 http://localhost:8080 → 看到登录页就行
`

**耗时**：~10 分钟

---

### 第 2 步：切换数据库为 H2（摆脱 MySQL 依赖）

**目的**：用户安装后不用装 MySQL，数据存在本地文件。

**操作**：
1. pom.xml 添加 H2 依赖（同时保留 MySQL 驱动用于开发）
2. pplication.yml 增加 h2 profile：文件模式存到 ~/.aethel/data
3. schema.sql 直接用（H2 兼容 MySQL 语法）

**改动文件**：
- pom.xml — 添加 H2
- pplication.yml — 添加 h2 配置 profile
- schema.sql — 适配 H2 方言（如有必要）

**耗时**：~30 分钟

**为什么要做**：用户电脑上大概率没有 MySQL，H2 是零配置的内嵌数据库。

> 也可以不做这步，如果用户自己有 MySQL 或者你部署到服务器上。但要做成独立 exe 给其他人用，最好是 H2。

---

### 第 3 步：创建 Electron 包装层

**目的**：Vue 前端以独立窗口运行，不再是浏览器标签页。

**项目结构**（新建目录 ethel-desktop/，与 backend/frontend-vue 平级）：

`
aethel-desktop/
├── package.json           # Electron 项目配置
├── main.js                # Electron 主进程入口
├── preload.js             # 预加载脚本
├── resources/
│   └── aethel.jar         # 第一步打包好的 Spring Boot jar
├── icons/
│   ├── icon.ico           # Windows 图标
│   └── icon.png           # 通用图标
└── build/                 # electron-builder 输出目录
`

**package.json** 内容概览：
`json
{
  "name": "aethel",
  "version": "1.0.0",
  "main": "main.js",
  "scripts": {
    "start": "electron .",
    "pack": "electron-builder --win portable",
    "dist": "electron-builder --win nsis"
  },
  "build": {
    "appId": "com.aethel.app",
    "productName": "以太伙伴 Aethel",
    "extraResources": ["resources/aethel.jar"],
    "win": {
      "target": ["nsis", "portable"],
      "icon": "icons/icon.ico"
    }
  },
  "devDependencies": {
    "electron": "^30.0.0",
    "electron-builder": "^24.0.0"
  }
}
`

**main.js** 核心逻辑：
`javascript
const { app, BrowserWindow } = require('electron');
const { spawn } = require('child_process');
const path = require('path');
const http = require('http');

let mainWindow;
let backendProcess;

// 等待后端就绪
function waitForBackend(url, timeout = 30000) {
  return new Promise((resolve, reject) => {
    const start = Date.now();
    const check = () => {
      http.get(url, (res) => resolve(true))
        .on('error', () => {
          if (Date.now() - start > timeout)
            reject(new Error('Backend timeout'));
          else setTimeout(check, 500);
        });
    };
    check();
  });
}

app.whenReady().then(async () => {
  // 1. 启动后端
  const jarPath = path.join(process.resourcesPath, 'aethel.jar');
  backendProcess = spawn('java', ['-jar', jarPath], {
    stdio: 'ignore'
  });

  // 2. 等待后端启动（最长 30 秒）
  await waitForBackend('http://localhost:8080/api/auth/login');

  // 3. 创建窗口
  mainWindow = new BrowserWindow({
    width: 1400, height: 900,
    icon: path.join(__dirname, 'icons', 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js') }
  });
  mainWindow.loadURL('http://localhost:8080');
});

// 关闭时杀掉后端
app.on('before-quit', () => {
  if (backendProcess) backendProcess.kill();
});
`

**耗时**：~3 小时（含调试）

---

### 第 4 步：打包成 exe 安装包

**操作**：
`ash
cd aethel-desktop
npm install
npm run dist    # 生成 Aethel Setup 1.0.0.exe
npm run pack    # 生成 Aethel 1.0.0.exe（便携版，免安装）
`

**输出**：
`
build/
├── Aethel Setup 1.0.0.exe    ← 安装包（推荐，~150MB）
└── Aethel 1.0.0.exe          ← 便携版（免安装，直接双击）
`

**耗时**：~30 分钟（首次打包需下载 Chromium）

---

## 四、对你现有项目的影响

| 维度 | 影响 |
|:-----|:------|
| **Vue 代码** | **零改动**，完全不变 |
| **后端代码** | 仅 pom.xml 加 H2 依赖，增一个 profile |
| **数据库** | 从 MySQL 切换到 H2 文件模式（数据不丢） |
| **API** | **完全不变** |
| **功能完整性** | **100% 保留** |
| **后续开发** | 继续在原有 Vue/Spring Boot 项目上开发，Electron 层不需要维护 |

---

## 五、分阶段建议

`
如果你时间紧（1 天搞定）
  第 1 步（前后端合一）→ 启动只用一个命令，先解决麻烦
  第 2 步（H2 切换）→ 摆脱 MySQL
  └─ 已经可以用：双击 dev.bat → 全功能可用

如果你想要真正软件（2 天）
  第 1 步 + 第 2 步
  第 3 步（Electron 包装）→ 独立窗口
  第 4 步（打包 exe）→ 发给朋友也能用
  └─ 最终：Aethel Setup.exe，双击安装，双击使用

如果你不急（先看效果）
  先做第 1 步 + 第 3 步（Electron 开发模式）
  → npm start 就能看到 Electron 窗口
  → 确认效果满意后再做第 4 步打包
`

---

## 六、注意事项

1. **Java 环境**：用户的电脑需要安装 Java 17+。Electron 安装包可以内嵌 JRE（包体会增加 ~50MB），也可以提示用户自行安装
2. **包体大小**：~150MB（其中 Chromium ~100MB，JRE ~50MB），这是 Electron 的通病
3. **数据迁移**：从 MySQL 切到 H2 时，已有数据需要导出/导入。Migration 方案可以单独讨论
4. **自动更新**：Electron 支持 auto-updater，后续可以加

---

## 七、最终推荐路线

| 阶段 | 内容 | 耗时 | 做不做 |
|:----|:-----|:----|:------|
| **Phase 0** | 前后端合一（后端托管前端） | 10min | ✅ **先做**，立即解决启动麻烦 |
| **Phase 1** | 数据库切换 H2 | 30min | ✅ **做**，让 app 可独立运行 |
| **Phase 2** | Electron 包装 | 3h | ✅ **看效果再决定** |
| **Phase 3** | 打包 exe | 30min | ✅ 做完 Phase 2 顺便完成 |

要不要先做 Phase 0（前后端合一）？只需要 10 分钟，你马上就不用开两个终端了。
