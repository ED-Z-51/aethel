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
    // 检查是否有 Vite 开发服务器在运行（热更新模式）
    const viteRunning = await new Promise((resolve) => {
      http.get("http://localhost:3000", (res) => resolve(true))
        .on("error", () => resolve(false));
    });

    let frontendUrl;
    if (viteRunning) {
      frontendUrl = "http://localhost:3000";
      console.log("检测到 Vite 开发服务器，启用热更新模式");
    } else {
      // 先检查后端是否已在运行（run.bat 可能已启动）
      const backendRunning = await new Promise((resolve) => {
        http.get("http://localhost:8080/api/auth/login", (res) => resolve(true))
          .on("error", () => resolve(false));
      });

      if (!backendRunning) {
        // 后端未运行，启动内嵌 jar
        let jarPath;
        if (app.isPackaged) {
          jarPath = path.join(process.resourcesPath, "backend.jar");
        } else {
          jarPath = path.join(__dirname, "..", "backend", "target", "aethel-backend-0.1.0.jar");
        }

        if (!fs.existsSync(jarPath)) {
          throw new Error("找不到 aethel-backend-0.1.0.jar，请先执行 cd backend && mvn package");
        }

        backendProcess = spawn("java", ["-jar", jarPath], {
          stdio: "ignore",
          windowsHide: true,
        });

        backendProcess.on("error", (err) => {
          console.error("后端启动失败:", err.message);
        });

        await waitForBackend("http://localhost:8080/api/auth/login");
        console.log("后端已就绪（从 jar 启动）");
      } else {
        console.log("后端已就绪（检测到已有进程）");
      }
      frontendUrl = "http://localhost:8080";
    }

    // 创建主窗口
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

    mainWindow.loadURL(frontendUrl);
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