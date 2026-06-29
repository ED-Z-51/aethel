const { app, BrowserWindow } = require("electron");
const { spawn } = require("child_process");
const path = require("path");
const http = require("http");
const fs = require("fs");

let mainWindow = null;
let backendProcess = null;

// 等待后端就绪（轮询 localhost:8080）
function waitForBackend(url, timeoutMs = 60000) {
  return new Promise((resolve, reject) => {
    const start = Date.now();
    const check = () => {
      http.get(url, (res) => resolve(true)).on("error", () => {
        if (Date.now() - start > timeoutMs) {
          reject(new Error("后端启动超时（60秒）"));
        } else {
          setTimeout(check, 500);
        }
      });
    };
    check();
  });
}

app.whenReady().then(async () => {
  try {
    // 1. 找到后端 jar
    let jarPath;
    if (app.isPackaged) {
      // 打包后：jar 在 resources 目录
      jarPath = path.join(process.resourcesPath, "backend.jar");
    } else {
      // 开发模式：指向 Maven 构建产物
      jarPath = path.join(__dirname, "..", "backend", "target", "aethel-backend-0.1.0.jar");
      // 如果 jar 不存在，尝试从项目根找
      if (!fs.existsSync(jarPath)) {
        jarPath = path.join(__dirname, "..", "backend", "target", "aethel-backend-0.1.0.jar");
      }
    }

    if (!fs.existsSync(jarPath)) {
      throw new Error("找不到后端程序 aethel-backend-0.1.0.jar，请先执行 mvn package");
    }

    // 2. 启动后端（隐藏控制台窗口）
    backendProcess = spawn("java", ["-jar", jarPath], {
      stdio: "ignore",
      windowsHide: true,
    });

    backendProcess.on("error", (err) => {
      console.error("后端启动失败:", err.message);
    });

    // 3. 等待后端就绪
    await waitForBackend("http://localhost:8080/api/auth/login");

    // 4. 创建主窗口
    mainWindow = new BrowserWindow({
      width: 1400,
      height: 900,
      minWidth: 1024,
      minHeight: 700,
      title: "以太伙伴 Aethel",
      icon: path.join(__dirname, "icons", "icon.png"),
      webPreferences: {
        preload: path.join(__dirname, "preload.js"),
        nodeIntegration: false,
        contextIsolation: true,
      },
    });

    mainWindow.loadURL("http://localhost:8080");
    mainWindow.setTitle("以太伙伴 Aethel");

    // 5. 窗口关闭时杀掉后端
    mainWindow.on("closed", () => {
      mainWindow = null;
      if (backendProcess) {
        backendProcess.kill();
        backendProcess = null;
      }
    });

  } catch (err) {
    console.error("启动失败:", err.message);
    // 显示错误对话框
    const { dialog } = require("electron");
    dialog.showErrorBox("启动失败", err.message);
    app.quit();
  }
});

// macOS 下的窗口恢复行为
app.on("window-all-closed", () => {
  if (backendProcess) {
    backendProcess.kill();
    backendProcess = null;
  }
  if (process.platform !== "darwin") {
    app.quit();
  }
});

app.on("activate", () => {
  if (mainWindow === null) {
    app.quit();
  }
});

// 应用退出前清理
app.on("before-quit", () => {
  if (backendProcess) {
    backendProcess.kill();
    backendProcess = null;
  }
});