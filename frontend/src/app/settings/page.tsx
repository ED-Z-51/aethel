"use client"

import { useEffect, useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { ThemeToggle } from "@/components/theme-toggle"
import { useThemeStore } from "@/lib/store"
import { settingsApi } from "@/lib/api"
import { Settings, User, Bell, Shield, Database, Key, HelpCircle, Check, X, LoaderCircle } from "lucide-react"

export default function SettingsPage() {
  const { theme } = useThemeStore()
  const [hasCustomKey, setHasCustomKey] = useState(false)
  const [apiKey, setApiKey] = useState("")
  const [apiUrl, setApiUrl] = useState("")
  const [model, setModel] = useState("")
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)

  useEffect(() => {
    loadApiKey()
  }, [])

  const loadApiKey = async () => {
    try {
      const res = await settingsApi.getApiKey()
      if (res.code === 200 && res.data) {
        setHasCustomKey(res.data.hasCustomKey)
        setApiUrl(res.data.api_url || "")
        setModel(res.data.model || "")
      }
    } catch { /* ignore */ }
    finally { setLoading(false) }
  }

  const handleSave = async () => {
    if (!apiKey.trim()) return
    setSaving(true)
    setMessage(null)
    try {
      const res = await settingsApi.saveApiKey(apiKey.trim(), model.trim() || undefined, apiUrl.trim() || undefined)
      if (res.code === 200) {
        setHasCustomKey(true)
        setMessage({ type: "success", text: "API Key 已保存，AI 对话将使用你的密钥" })
        setApiKey("")
      } else {
        setMessage({ type: "error", text: res.message || "保存失败" })
      }
    } catch {
      setMessage({ type: "error", text: "保存失败，请检查网络" })
    }
    finally { setSaving(false) }
  }

  const handleDelete = async () => {
    setSaving(true)
    setMessage(null)
    try {
      await settingsApi.deleteApiKey()
      setHasCustomKey(false)
      setApiKey("")
      setApiUrl("")
      setMessage({ type: "success", text: "已恢复默认 DeepSeek 配置" })
    } catch {
      setMessage({ type: "error", text: "删除失败" })
    }
    finally { setSaving(false) }
  }

  const settingsSections = [
    {
      title: "账户设置",
      icon: User,
      items: [
        { label: "个人信息", description: "编辑姓名、邮箱等" },
        { label: "密码修改", description: "更新登录密码" },
      ],
    },
    {
      title: "通知设置",
      icon: Bell,
      items: [
        { label: "消息通知", description: "接收 AI 建议提醒" },
        { label: "关键节点提醒", description: "重要时间点通知" },
      ],
    },
    {
      title: "数据管理",
      icon: Database,
      items: [
        { label: "数据导出", description: "导出所有数据" },
        { label: "存储空间", description: "查看使用情况" },
      ],
    },
    {
      title: "帮助与支持",
      icon: HelpCircle,
      items: [
        { label: "使用指南", description: "产品使用教程" },
        { label: "常见问题", description: "FAQ 解答" },
      ],
    },
  ]

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center gap-2 mb-1">
            <Settings className="h-5 w-5" />
            <h1 className="text-xl font-semibold">设置</h1>
          </div>
          <p className="text-sm text-muted-foreground">个性化你的 Aethel 体验</p>
        </div>

        {/* Theme Section */}
        <div className="mb-6 p-5 rounded-lg border border-border bg-card">
          <h2 className="font-medium mb-3">外观</h2>
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium">主题模式</p>
              <p className="text-xs text-muted-foreground mt-1">
                {theme === "light" ? "浅色模式" : "深色模式"}
              </p>
            </div>
            <ThemeToggle />
          </div>
        </div>

        {/* API Key 设置（独立卡片，始终展开） */}
        <div className="mb-6 p-5 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-4">
            <Key className="h-5 w-5 text-muted-foreground" />
            <h2 className="font-medium">API 密钥</h2>
          </div>

          {loading ? (
            <div className="flex items-center gap-2 text-sm text-muted-foreground">
              <LoaderCircle className="h-4 w-4 animate-spin" />
              加载中...
            </div>
          ) : (
            <div className="space-y-4">
              {/* 当前状态 */}
              <div className="flex items-center gap-2 text-sm">
                <span className="text-muted-foreground">当前：</span>
                {hasCustomKey ? (
                  <span className="flex items-center gap-1 text-green-600">
                    <Check className="h-3 w-3" />
                    使用自定义密钥
                  </span>
                ) : (
                  <span className="text-foreground">DeepSeek（默认）</span>
                )}
              </div>

              {/* API Key 输入 */}
              <div>
                <label className="block text-sm font-medium mb-1.5">DeepSeek API Key</label>
                <input
                  type="password"
                  value={apiKey}
                  onChange={(e) => setApiKey(e.target.value)}
                  placeholder={hasCustomKey ? "输入新 Key 以更新" : "sk-..."}
                  className="block w-full rounded-lg border border-border bg-muted/30 px-3 py-2 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary"
                />
              </div>

              {/* 自定义 API 地址（可选） */}
              <div>
                <label className="block text-sm font-medium mb-1.5">
                  API 地址 <span className="text-muted-foreground font-normal">（可选，默认 DeepSeek）</span>
                </label>
                <input
                  type="text"
                  value={apiUrl}
                  onChange={(e) => setApiUrl(e.target.value)}
                  placeholder="https://api.deepseek.com/v1/chat/completions"
                  className="block w-full rounded-lg border border-border bg-muted/30 px-3 py-2 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary"
                />
              </div>

              {/* 模型名（可选） */}
              <div>
                <label className="block text-sm font-medium mb-1.5">
                  模型名 <span className="text-muted-foreground font-normal">（可选，默认 deepseek-v4-flash）</span>
                </label>
                <input
                  type="text"
                  value={model}
                  onChange={(e) => setModel(e.target.value)}
                  placeholder="deepseek-v4-flash"
                  className="block w-full rounded-lg border border-border bg-muted/30 px-3 py-2 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary"
                />
              </div>

              {/* 提示信息 */}
              {message && (
                <div className={`text-sm px-3 py-2 rounded-md ${
                  message.type === "success"
                    ? "bg-green-500/10 text-green-600"
                    : "bg-red-500/10 text-red-600"
                }`}>
                  {message.text}
                </div>
              )}

              {/* 按钮 */}
              <div className="flex gap-2">
                <button
                  onClick={handleSave}
                  disabled={saving || !apiKey.trim()}
                  className="px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm font-medium hover:bg-primary/90 disabled:opacity-50 transition-colors"
                >
                  {saving ? "保存中..." : "保存"}
                </button>
                {hasCustomKey && (
                  <button
                    onClick={handleDelete}
                    disabled={saving}
                    className="px-4 py-2 rounded-lg border border-border text-sm text-muted-foreground hover:bg-muted transition-colors"
                  >
                    恢复默认
                  </button>
                )}
              </div>

              <p className="text-xs text-muted-foreground">
                未设置时使用服务端默认 DeepSeek 配置。自定义后所有 AI 对话将使用你的密钥。
              </p>
            </div>
          )}
        </div>

        {/* Settings Sections */}
        <div className="grid grid-cols-2 gap-4">
          {settingsSections.map((section, index) => {
            const Icon = section.icon
            return (
              <div
                key={index}
                className="p-5 rounded-lg border border-border bg-card"
              >
                <div className="flex items-center gap-2 mb-4">
                  <Icon className="h-5 w-5 text-muted-foreground" />
                  <h2 className="font-medium">{section.title}</h2>
                </div>
                <div className="space-y-3">
                  {section.items.map((item, itemIndex) => (
                    <button
                      key={itemIndex}
                      className="w-full text-left p-3 rounded-md border border-border hover:bg-muted/50 transition-colors"
                    >
                      <p className="text-sm font-medium">{item.label}</p>
                      <p className="text-xs text-muted-foreground mt-0.5">
                        {item.description}
                      </p>
                    </button>
                  ))}
                </div>
              </div>
            )
          })}
        </div>
      </div>
    </AppLayout>
  )
}
