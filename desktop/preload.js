const { contextBridge } = require("electron");

// 暴露给渲染进程的信息（后续可扩展）
contextBridge.exposeInMainWorld("aethel", {
  platform: process.platform,
  version: "1.0.0",
});