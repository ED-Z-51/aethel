"use client"

import { AppLayout } from "@/components/app-layout"
import { ThemeToggle } from "@/components/theme-toggle"
import { useThemeStore } from "@/lib/store"
import { Settings, User, Bell, Shield, Database, Key, HelpCircle } from "lucide-react"

export default function SettingsPage() {
  const { theme } = useThemeStore()

  const settingsSections = [
    {
      title: "账户设置",
      icon: User,
      items: [
        { label: "个人信息", description: "编辑姓名、邮箱等" },
        { label: "密码修改", description: "更新登录密码" },
        { label: "账号安全", description: "两步验证、登录记录" },
      ],
    },
    {
      title: "通知设置",
      icon: Bell,
      items: [
        { label: "消息通知", description: "接收 AI 建议提醒" },
        { label: "邮件通知", description: "周报、月报推送" },
        { label: "关键节点提醒", description: "重要时间点通知" },
      ],
    },
    {
      title: "隐私与安全",
      icon: Shield,
      items: [
        { label: "数据权限", description: "管理 Agent 间数据共享" },
        { label: "记忆管理", description: "查看、导出记忆数据" },
        { label: "数据删除", description: "清除历史数据" },
      ],
    },
    {
      title: "数据管理",
      icon: Database,
      items: [
        { label: "数据导出", description: "导出所有数据" },
        { label: "数据备份", description: "云端备份设置" },
        { label: "存储空间", description: "查看使用情况" },
      ],
    },
    {
      title: "API 设置",
      icon: Key,
      items: [
        { label: "模型配置", description: "选择 LLM 模型" },
        { label: "API 密钥", description: "管理 DeepSeek 密钥" },
        { label: "接口设置", description: "API 地址、超时配置" },
      ],
    },
    {
      title: "帮助与支持",
      icon: HelpCircle,
      items: [
        { label: "使用指南", description: "产品使用教程" },
        { label: "常见问题", description: "FAQ 解答" },
        { label: "联系客服", description: "获取技术支持" },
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