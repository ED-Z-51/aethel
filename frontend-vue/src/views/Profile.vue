<template>
  <AppLayout>
    <div class="p-6">
      <div class="mb-6">
        <div class="flex items-center justify-between mb-1">
          <div class="flex items-center gap-2">
            <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
            <h1 class="text-xl font-semibold">个人中心</h1>
          </div>
          <div class="flex items-center gap-2">
            <button @click="handleExport" :disabled="exporting" class="flex items-center gap-1.5 px-3 py-1.5 rounded-md border border-border text-sm hover:bg-muted disabled:opacity-50">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
              {{ exporting ? "导出中..." : "导出信息包" }}
            </button>
            <button @click="fileInput.click()" class="flex items-center gap-1.5 px-3 py-1.5 rounded-md border border-border text-sm hover:bg-muted">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
              导入信息包
            </button>
            <input ref="fileInput" type="file" accept=".json" @change="handleImport" class="hidden" />
          </div>
        </div>
        <p class="text-sm text-muted-foreground">Agent 对你的认知和数据报告</p>
        <p v-if="importMsg" class="text-xs mt-1 text-primary">{{ importMsg }}</p>
      </div>
      <!-- tabs -->
      <div class="flex gap-1 mb-6 p-1 rounded-lg bg-muted w-fit">
        <button v-for="t in tabs" :key="t.key" @click="activeTab=t.key"
          :class="['flex items-center gap-1.5 px-4 py-1.5 rounded-md text-sm transition-colors', activeTab===t.key ? 'bg-background shadow-sm font-medium' : 'text-muted-foreground hover:text-foreground']"
          v-html="t.iconHtml"></button>
      </div>
      <!-- cognition tab -->
      <div v-if="activeTab==='cognition'" class="space-y-6">
        <div v-if="loading" class="flex justify-center py-16"><svg class="h-8 w-8 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
        <div v-else-if="!profile" class="p-6 text-center py-16">
          <svg class="h-12 w-12 text-muted-foreground mx-auto mb-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 7a4 4 0 0 0-8 0v4a4 4 0 0 0 8 0V7z"/><path d="M12 17v3"/></svg>
          <h3 class="font-semibold mb-2">Agent 还在了解你</h3>
          <p class="text-sm text-muted-foreground">多和私人助理聊聊吧，AI 会逐渐建立对你的认知</p>
        </div>
        <div v-else class="space-y-6">
          <!-- Edit mode toggle -->
          <div class="flex justify-end">
            <button @click="toggleEdit" class="flex items-center gap-1 px-3 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors">
              <svg v-if="!editMode" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
              {{ editMode ? "完成编辑" : "编辑信息包" }}
            </button>
          </div>
          <!-- Profile summary -->
          <div class="p-5 rounded-lg border border-border bg-card">
            <div class="flex items-center gap-2 mb-3">
              <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 7a4 4 0 0 0-8 0v4a4 4 0 0 0 8 0V7z"/><path d="M12 17v3"/></svg>
              <h3 class="text-sm font-medium">AI 对你的认知</h3>
            </div>
            <textarea v-if="editMode" v-model="editData.summary" rows="6"
              class="w-full text-sm px-3 py-2 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary resize-y leading-relaxed font-sans"
              placeholder="Agent 还在了解你"></textarea>
            <p v-else class="text-sm text-muted-foreground whitespace-pre-line leading-relaxed">{{ profile.summary || "Agent 还在了解你" }}</p>
          </div>
          <!-- Editable info fields -->
          <div class="p-5 rounded-lg border border-border bg-card space-y-4">
            <div class="flex items-center gap-2 mb-1">
              <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
              <h3 class="text-sm font-medium">基本信息</h3>
            </div>
            <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label class="text-xs text-muted-foreground block mb-1">🎯 终极目标</label>
                <input v-if="editMode" v-model="editData.goal" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <p v-else class="text-sm">{{ profile.goal || "未设定" }}</p>
              </div>
              <div>
                <label class="text-xs text-muted-foreground block mb-1">🏫 目标院校</label>
                <input v-if="editMode" v-model="editData.targetSchool" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <p v-else class="text-sm">{{ profile.targetSchool || "未设定" }}</p>
              </div>
              <div>
                <label class="text-xs text-muted-foreground block mb-1">📚 目标专业</label>
                <input v-if="editMode" v-model="editData.targetMajor" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <p v-else class="text-sm">{{ profile.targetMajor || "未设定" }}</p>
              </div>
              <div>
                <label class="text-xs text-muted-foreground block mb-1">📖 个人背景</label>
                <input v-if="editMode" v-model="editData.background" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <p v-else class="text-sm">{{ profile.background || "未设定" }}</p>
              </div>
              <div>
                <label class="text-xs text-muted-foreground block mb-1">📌 当前阶段</label>
                <input v-if="editMode" v-model="editData.currentPhase" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <p v-else class="text-sm">{{ profile.currentPhase || "未设定" }}</p>
              </div>
              <div>
                <label class="text-xs text-muted-foreground block mb-1">⏱ 每日可用小时</label>
                <input v-if="editMode" v-model.number="editData.dailyCapacity" type="number" min="0" max="24" step="0.5" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <p v-else class="text-sm">{{ profile.dailyCapacity ? profile.dailyCapacity + "h" : "未设定" }}</p>
              </div>
            </div>
            <div>
              <label class="text-xs text-muted-foreground block mb-1">📋 核心策略</label>
              <textarea v-if="editMode" v-model="editData.strategyNotes" rows="3" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary resize-y"></textarea>
              <p v-else class="text-sm whitespace-pre-line">{{ profile.strategyNotes || "暂无" }}</p>
            </div>
            <div>
              <label class="text-xs text-muted-foreground block mb-1">⚠️ 当前风险点</label>
              <textarea v-if="editMode" v-model="editData.riskFactors" rows="2" class="w-full text-sm px-3 py-1.5 rounded-md border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary resize-y"></textarea>
              <p v-else class="text-sm whitespace-pre-line">{{ profile.riskFactors || "暂无" }}</p>
            </div>
            <div v-if="editMode" class="flex justify-end gap-2 pt-2 border-t border-border">
              <button @click="cancelEdit" class="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground">取消</button>
              <button @click="saveProfile" :disabled="saving" class="flex items-center gap-1 px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
                <svg v-if="saving" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                {{ saving ? "保存中..." : "保存修改" }}
              </button>
            </div>
          </div>
          <!-- tags -->
          <div v-if="strengthTags.length||weaknessTags.length" class="p-5 rounded-lg border border-border bg-card space-y-4">
            <div v-if="strengthTags.length">
              <p class="text-xs font-medium text-muted-foreground mb-2">优势标签</p>
              <div class="flex flex-wrap gap-2">
                <div v-for="tag in strengthTags" :key="tag.tag||tag" class="flex items-center gap-1.5 px-3 py-1.5 rounded-full border bg-green-500/10 border-green-500/20">
                  <span class="text-sm">{{ tag.tag || tag }}</span>
                  <span class="text-[10px] px-1.5 py-0.5 rounded-full" :class="confClass(tag.confidence)">{{ confLabel(tag.confidence) }}</span>
                  <button v-if="tag.reason||tag.source" class="text-muted-foreground hover:text-foreground" :title="tag.reason||tag.source"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg></button>
                  <button @click="openCorr(tag,'strength')" class="text-muted-foreground hover:text-primary ml-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg></button>
                </div>
              </div>
            </div>
            <div v-if="weaknessTags.length">
              <p class="text-xs font-medium text-muted-foreground mb-2">待加强项</p>
              <div class="flex flex-wrap gap-2">
                <div v-for="tag in weaknessTags" :key="tag.tag||tag" class="flex items-center gap-1.5 px-3 py-1.5 rounded-full border bg-yellow-500/10 border-yellow-500/20">
                  <span class="text-sm">{{ tag.tag || tag }}</span>
                  <span class="text-[10px] px-1.5 py-0.5 rounded-full" :class="confClass(tag.confidence)">{{ confLabel(tag.confidence) }}</span>
                  <button v-if="tag.reason||tag.source" class="text-muted-foreground hover:text-foreground" :title="tag.reason||tag.source"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg></button>
                  <button @click="openCorr(tag,'weakness')" class="text-muted-foreground hover:text-primary ml-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg></button>
                </div>
              </div>
            </div>
          </div>
          <div class="text-xs text-muted-foreground">画像版本: {{ profile.version || "v1.0" }}{{ profile.lastUpdated ? " · 最后更新: "+new Date(profile.lastUpdated).toLocaleDateString() : "" }}</div>
          <!-- CorrectionModal -->
          <div v-if="correctTag" class="fixed inset-0 z-50 flex items-center justify-center bg-black/20" @click="correctTag=null">
            <div class="w-96 p-6 rounded-xl border border-border bg-card shadow-lg" @click.stop>
              <div class="flex items-center justify-between mb-4"><h3 class="font-semibold">校正标签</h3><button @click="correctTag=null" class="p-1 rounded-md hover:bg-muted"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button></div>
              <p class="text-sm mb-1 text-muted-foreground">标签：<span class="font-medium text-foreground">{{ correctTag.tag.tag||correctTag.tag }}</span></p>
              <p v-if="correctTag.tag.reason" class="text-xs text-muted-foreground mb-4">依据：{{ correctTag.tag.reason }}</p>
              <div class="space-y-2 mb-4">
                <button v-for="opt in corrOpts" :key="opt.v" @click="corrAction=opt.v"
                  :class="['w-full flex items-center gap-3 p-3 rounded-md border text-left transition-colors', corrAction===opt.v ? 'border-primary bg-primary/5' : 'border-border hover:bg-muted']">
                  <span :class="corrAction===opt.v ? 'text-primary' : 'text-muted-foreground'" v-html="opt.icn"></span>
                  <div><p class="text-sm font-medium">{{ opt.label }}</p><p class="text-xs text-muted-foreground">{{ opt.desc }}</p></div>
                </button>
              </div>
              <input v-if="corrAction==='update'" v-model="corrUpdatedTag" class="w-full px-3 py-2 rounded-md border border-border bg-background text-sm mb-3 focus:outline-none focus:ring-1 focus:ring-primary" />
              <textarea v-if="corrAction==='reject'" v-model="corrReason" placeholder="说明为什么这个标签不准确..." class="w-full px-3 py-2 rounded-md border border-border bg-background text-sm resize-none h-16 mb-3 focus:outline-none focus:ring-1 focus:ring-primary"></textarea>
              <div class="flex justify-end gap-2">
                <button @click="correctTag=null" class="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground">取消</button>
                <button @click="submitCorr" :disabled="corrSaving" class="px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">{{ corrSaving?"保存中...":"提交校正" }}</button>
              </div>
            </div>
          </div>
        </div>
      </div>
      <!-- report tab -->
      <div v-if="activeTab==='report'" class="space-y-6">
        <div v-if="rptLoading" class="flex justify-center py-16"><svg class="h-8 w-8 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
        <div v-else class="space-y-6">
          <div class="grid grid-cols-2 gap-4">
            <div v-for="(s,i) in reportStats" :key="i" class="p-4 rounded-lg border border-border bg-card"><p class="text-xs text-muted-foreground mb-1">{{ s.label }}</p><p class="text-xl font-bold">{{ s.value }}</p></div>
          </div>
          <div class="p-5 rounded-lg border border-border bg-card">
            <div class="flex items-center gap-2 mb-4"><svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 7a4 4 0 0 0-8 0v4a4 4 0 0 0 8 0V7z"/><path d="M12 17v3"/></svg><h3 class="font-semibold">AI 洞察</h3></div>
            <div class="space-y-3">
              <div v-for="(s,i) in rpt?.ai_insights?.strengths" :key="'s'+i" class="flex items-start gap-3">
                <div class="p-1.5 rounded-md bg-green-500/10 text-green-600 mt-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg></div>
                <div><p class="text-sm font-medium">{{ s.title }}</p><p class="text-sm text-muted-foreground">{{ s.description }}</p></div>
              </div>
              <div v-for="(r,i) in rpt?.ai_insights?.risks" :key="'r'+i" class="flex items-start gap-3">
                <div class="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600 mt-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg></div>
                <div><p class="text-sm font-medium">{{ r.title }}</p><p class="text-sm text-muted-foreground">{{ r.description }}</p></div>
              </div>
            </div>
          </div>
          <div class="p-5 rounded-lg border border-primary/20 bg-primary/5">
            <div class="flex items-center gap-2 mb-3"><svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg><h3 class="font-semibold">AI 建议</h3></div>
            <div v-if="rpt?.suggestions?.length" class="space-y-2">
              <div v-for="(s,i) in rpt.suggestions" :key="i" class="flex items-start gap-2 p-2">
                <div class="p-1 rounded bg-primary/10 text-primary mt-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div>
                <p class="text-sm">{{ s }}</p>
              </div>
            </div>
            <p v-else class="text-sm text-muted-foreground">暂无建议</p>
          </div>
          <p class="text-xs text-muted-foreground">报告日期：{{ rpt?.date ?? "今日" }}</p>
        </div>
      </div>
      <!-- daily history tab -->
      <div v-if="activeTab==='dailyHistory'" class="space-y-4">
        <div v-if="rptLoading2" class="flex justify-center py-16"><svg class="h-6 w-6 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
        <div v-else-if="reports.length===0" class="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">
          <svg class="h-10 w-10 mx-auto mb-3 opacity-30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
          <p>暂无日报记录</p><p class="text-xs mt-1">在聊天页面点击「总结日报」生成首份日报</p>
        </div>
        <div v-else class="grid grid-cols-3 gap-4">
          <div class="col-span-1 max-h-[600px] overflow-y-auto space-y-2 pr-2">
            <button v-for="r in reports" :key="r.report_id" @click="selectedReport=r"
              :class="['w-full text-left p-3 rounded-lg border transition-colors', selectedReport?.report_id===r.report_id ? 'border-primary bg-primary/5' : 'border-border hover:bg-muted']">
              <div class="flex items-center justify-between mb-1"><span class="text-sm font-medium">{{ fmtDate(r.report_date) }}</span><span v-if="r.created_at" class="text-xs text-muted-foreground">{{ fmtTime(r.created_at) }}</span></div>
              <p class="text-xs text-muted-foreground line-clamp-2">{{ r.full_report || r.ai_insight || "暂无日报内容" }}</p>
            </button>
          </div>
          <div class="col-span-2">
            <div v-if="selectedReport" class="p-6 rounded-lg border border-border bg-card">
              <div class="flex items-center justify-between mb-4"><h3 class="font-semibold">日报预览</h3><span class="text-sm text-muted-foreground">{{ selectedReport.report_date }}</span></div>
              <div class="space-y-4">
                <div><p class="text-xs font-medium text-muted-foreground mb-2">完整日报</p><p class="text-sm leading-relaxed whitespace-pre-wrap bg-muted/50 rounded-md p-3">{{ selectedReport.full_report || "暂无完整日报内容" }}</p></div>
                <div v-if="selectedReport.ai_insight"><p class="text-xs font-medium text-muted-foreground mb-2">AI 洞察</p><p class="text-sm leading-relaxed bg-muted/50 rounded-md p-3">{{ selectedReport.ai_insight }}</p></div>
                <div v-if="selectedReport.adjustment_summary"><p class="text-xs font-medium text-muted-foreground mb-2">调整摘要</p><p class="text-sm text-primary bg-primary/5 rounded-md p-3">{{ selectedReport.adjustment_summary }}</p></div>
                <div class="flex items-center gap-2">
                  <span class="px-2 py-0.5 rounded text-xs" :class="selectedReport.status==='final' ? 'bg-green-500/10 text-green-600' : 'bg-yellow-500/10 text-yellow-600'">{{ selectedReport.status==='final' ? '已完成' : '草稿' }}</span>
                  <span v-if="selectedReport.created_at" class="text-xs text-muted-foreground">创建于 {{ fmtTime(selectedReport.created_at) }}</span>
                </div>
              </div>
            </div>
            <div v-else class="h-full flex items-center justify-center border border-border rounded-lg bg-muted/30">
              <div class="text-center text-sm text-muted-foreground"><svg class="h-8 w-8 mx-auto mb-2 opacity-30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg><p>选择一份日报查看详情</p></div>
            </div>
          </div>
        </div>
      </div>
      <!-- evaluation tab -->
      <div v-if="activeTab==='evaluation'" class="space-y-4">
        <div v-if="rptLoading3" class="flex justify-center py-16"><svg class="h-6 w-6 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
        <div v-else-if="agentReports.length===0" class="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">
          <svg class="h-10 w-10 mx-auto mb-3 opacity-30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
          <p>暂无能力报告</p><p class="text-xs mt-1">在定制 Agent 页面为关联主目标的 Agent 生成能力报告</p>
        </div>
        <div v-for="r in agentReports" :key="r.report_id"
          :class="['rounded-lg border border-border bg-card overflow-hidden', r.status==='new' ? 'ring-1 ring-blue-400/30' : '']">
          <button @click="expandedId = expandedId===r.report_id ? null : r.report_id"
            class="w-full flex items-center justify-between p-4 hover:bg-muted/50 text-left">
            <div class="flex items-center gap-3">
              <div class="p-2 rounded-md" :class="r.status==='new' ? 'bg-blue-500/10' : 'bg-muted'">
                <svg class="h-4 w-4" :class="r.status==='new' ? 'text-blue-600' : 'text-muted-foreground'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
              </div>
              <div>
                <p class="text-sm font-medium">{{ r.agent_name || "未知 Agent" }}<span v-if="r.agent_role" class="text-xs text-muted-foreground ml-1">({{ r.agent_role }})</span></p>
                <p class="text-xs text-muted-foreground">{{ r.report_type==='weekly_assessment' ? '周评估' : '能力变化' }}报告 · {{ fmtDate(r.created_at) }} <span class="ml-2 px-1.5 py-0.5 rounded text-[10px] border" :class="statusStyle(r.status)">{{ statusIcon(r.status) }} {{ statusLabel(r.status) }}</span></p>
              </div>
            </div>
            <svg class="h-4 w-4 text-muted-foreground transition-transform" :class="expandedId===r.report_id ? 'rotate-180' : ''" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m6 9 6 6 6-6"/></svg>
          </button>
          <div v-if="expandedId===r.report_id" class="px-4 pb-4 space-y-2 border-t border-border pt-3">
            <div v-if="r.weakness_tags"><p class="text-xs font-medium text-muted-foreground mb-1">待加强项</p><div class="flex flex-wrap gap-1.5"><span v-for="(t,i) in parseTags(r.weakness_tags)" :key="i" class="text-xs px-2 py-0.5 rounded-full bg-yellow-500/10 text-yellow-700 border border-yellow-500/20">{{ t.tag || t }}</span></div></div>
            <div v-if="r.tactical_suggestion"><p class="text-xs font-medium text-muted-foreground mb-1">策略建议</p><p class="text-sm text-foreground bg-muted/50 rounded-md p-2">{{ r.tactical_suggestion }}</p></div>
            <p v-if="r.period_start && r.period_end" class="text-[10px] text-muted-foreground">评估周期：{{ r.period_start }} ~ {{ r.period_end }}</p>
            <button @click="deleteAgentReport(r)" :disabled="deletingId===r.report_id" class="flex items-center gap-1 text-xs text-red-500 hover:text-red-700 disabled:opacity-50">
              <svg v-if="deletingId===r.report_id" class="h-3 w-3 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
              <svg v-else class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
              删除报告
            </button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { memoryApi, reportsApi, agentsApi } from "@/api/index.js"

const activeTab = ref("cognition"); const profile = ref(null); const loading = ref(true)
const reports = ref([]); const rptLoading2 = ref(true); const selectedReport = ref(null)
const agentReports = ref([]); const rptLoading3 = ref(true); const expandedId = ref(null); const deletingId = ref(null)
const exporting = ref(false); const importMsg = ref(""); const fileInput = ref(null)
const rpt = ref(null); const rptLoading = ref(true)
const tabs = [
  { key:"cognition", label:"Agent认知", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 7a4 4 0 0 0-8 0v4a4 4 0 0 0 8 0V7z"/><path d="M12 17v3"/></svg> Agent认知' },
  { key:"report", label:"数据报告", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg> 数据报告' },
  { key:"dailyHistory", label:"日报历史", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg> 日报历史' },
  { key:"evaluation", label:"评估报告中心", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg> 评估报告中心' },
]

const reportStats = computed(() => [
  { label:"任务完成率", value: Math.round((rpt.value?.stats?.completion_rate||0)*100)+"%" },
  { label:"专注时长", value: (rpt.value?.stats?.focus_minutes||0)+"分钟" },
  { label:"连续天数", value: (rpt.value?.stats?.streak_days||0)+"天" },
  { label:"中断提醒", value: interruptionDays(rpt.value?.zero_day_warnings)+"天" },
])

function fmtDate(d) { try { const dt = new Date(d); const n = new Date(); const y = new Date(n); y.setDate(y.getDate()-1); if(dt.toDateString()===n.toDateString()) return "今天"; if(dt.toDateString()===y.toDateString()) return "昨天"; return dt.toLocaleDateString("zh-CN",{month:"short",day:"numeric"}) } catch { return d } }
function fmtTime(d) { try { return new Date(d).toLocaleTimeString("zh-CN",{hour:"2-digit",minute:"2-digit"}) } catch { return "" } }
function parseTags(j) { try { const p = JSON.parse(j); return Array.isArray(p) ? p : [{tag:j}] } catch { return [{tag:j}] } }
function statusStyle(s) { return s==="new" ? "bg-blue-500/10 text-blue-600 border-blue-500/20" : s==="in_info_package" ? "bg-green-500/10 text-green-600 border-green-500/20" : "bg-gray-500/10 text-gray-500 border-gray-500/20" }
function statusIcon(s) { return s==="new" ? "🆕" : s==="in_info_package" ? "✅" : "📦" }
function statusLabel(s) { return s==="new" ? "新报告" : s==="in_info_package" ? "信息包中" : "已存档" }

// Correction modal state
const correctTag = ref(null); const corrAction = ref("confirm"); const corrUpdatedTag = ref(""); const corrReason = ref(""); const corrSaving = ref(false)
const corrOpts = [
  { v:"confirm", label:"这个标签准确", desc:"确认标签正确", icn:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 9V5a3 3 0 0 0-3-3l-4 9v11h11.28a2 2 0 0 0 2-1.7l1.38-9a2 2 0 0 0-2-2.3zM7 22H4a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2h3"/></svg>' },
  { v:"reject", label:"不准确", desc:"这个标签不符合我的情况", icn:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 15v4a3 3 0 0 0 3 3l4-9V2H5.72a2 2 0 0 0-2 1.7l-1.38 9a2 2 0 0 0 2 2.3zm7-13h2.67A2.31 2.31 0 0 1 22 4v7a2.31 2.31 0 0 1-2.33 2H17"/></svg>' },
  { v:"update", label:"修改标签", desc:"改成更准确的描述", icn:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>' },
]
const strengthTags = computed(() => parseTagsFromProfile(profile.value?.strength_tags))
const weaknessTags = computed(() => parseTagsFromProfile(profile.value?.weakness_tags))

// Inline edit state
const editMode = ref(false)
const editData = ref({})
const saving = ref(false)

function toggleEdit() {
  if (!editMode.value) {
    const p = profile.value || {}
    editData.value = {
      summary: p.summary || "",
      goal: p.goal || "",
      targetSchool: p.targetSchool || p.target_school || "",
      targetMajor: p.targetMajor || p.target_major || "",
      background: p.background || "",
      currentPhase: p.currentPhase || p.current_phase || "",
      dailyCapacity: p.dailyCapacity || p.daily_capacity || null,
      strategyNotes: p.strategyNotes || p.strategy_notes || "",
      riskFactors: p.riskFactors || p.risk_factors || "",
    }
    editMode.value = true
  } else {
    editMode.value = false
  }
}

function cancelEdit() {
  editMode.value = false
}

async function saveProfile() {
  saving.value = true
  try {
    const data = {}
    const ed = editData.value
    const p = profile.value || {}
    if (ed.goal !== (p.goal || "")) data.goal = ed.goal
    if (ed.targetSchool !== (p.targetSchool || p.target_school || "")) data.target_school = ed.targetSchool
    if (ed.targetMajor !== (p.targetMajor || p.target_major || "")) data.target_major = ed.targetMajor
    if (ed.background !== (p.background || "")) data.background = ed.background
    if (ed.currentPhase !== (p.currentPhase || p.current_phase || "")) data.current_phase = ed.currentPhase
    if (ed.strategyNotes !== (p.strategyNotes || p.strategy_notes || "")) data.strategy_notes = ed.strategyNotes
    if (ed.riskFactors !== (p.riskFactors || p.risk_factors || "")) data.risk_factors = ed.riskFactors
    if (ed.summary !== (p.summary || "")) data.summary = ed.summary
    if (ed.dailyCapacity !== (p.dailyCapacity || p.daily_capacity || null)) data.daily_capacity = ed.dailyCapacity || 0
    if (Object.keys(data).length === 0) { editMode.value = false; return }
    const res = await memoryApi.updateProfile(data)
    if (res.code === 200) {
      profile.value = res.data
      editMode.value = false
    } else {
      alert("保存失败：" + (res.message || "请稍后再试"))
    }
  } catch {
    alert("保存失败，请稍后再试")
  } finally {
    saving.value = false
  }
}

function parseTagsFromProfile(json) { if(!json) return []; try { const p=JSON.parse(json); return Array.isArray(p)?p:[{tag:json,confidence:"low"}] } catch { return [{tag:json,confidence:"low"}] } }
function confClass(c) { const m={high:"bg-green-500/10 text-green-600",medium:"bg-yellow-500/10 text-yellow-600",low:"bg-orange-500/10 text-orange-600",corrected:"bg-blue-500/10 text-blue-600"}; return m[c?.toLowerCase()]||m.low }
function confLabel(c) { const m={high:"高",medium:"中",low:"低",corrected:"已校正"}; return m[c?.toLowerCase()]||m.low }
function interruptionDays(warnings) { return Array.isArray(warnings) ? Math.max(0, ...warnings.map(w => Number(w.streak_days ?? w.streakDays ?? 0))) : 0 }
function openCorr(tag, type) { correctTag.value={tag,type}; corrAction.value="confirm"; corrUpdatedTag.value=tag.tag||tag; corrReason.value="" }
async function submitCorr() {
  if(!correctTag.value) return; corrSaving.value=true
  try {
    const res=await memoryApi.correctTag({ tagType:correctTag.value.type, tagName:correctTag.value.tag.tag||correctTag.value.tag, correction:corrAction.value, updatedTag:corrAction.value==="update"?corrUpdatedTag.value:undefined, reason:corrReason.value||undefined })
    if(res.code===200&&res.data) profile.value=res.data
    correctTag.value=null
  } catch { alert("校正失败，请重试") } finally { corrSaving.value=false }
}

async function loadProfile() { try { const res=await memoryApi.getProfile(); if(res.code===200&&res.data) profile.value=res.data } catch {} finally { loading.value=false } }
async function loadReport() { try { const res=await reportsApi.getDaily(); if(res.code===200&&res.data) rpt.value=res.data } catch {} finally { rptLoading.value=false } }
async function loadReports() {
  try {
    const res=await reportsApi.getDailyHistory(30)
    if(res.code===200&&Array.isArray(res.data)) reports.value=res.data.map(normalizeDailyReport)
  } catch {} finally { rptLoading2.value=false }
}
function normalizeDailyReport(item) {
  return {
    ...item,
    report_id: item.report_id || item.reportId,
    report_date: item.report_date || item.reportDate,
    created_at: item.created_at || item.createdAt,
    ai_insight: item.ai_insight || item.aiInsight,
    adjustment_summary: item.adjustment_summary || item.adjustmentSummary,
    full_report: item.full_report || item.fullReport || extractReportFromContent(item.content),
  }
}
function extractReportFromContent(content) {
  if (!content) return ""
  if (typeof content === "object") return content.reply || ""
  try {
    const parsed = JSON.parse(content)
    return parsed?.reply || content
  } catch {
    return content
  }
}
async function loadAgentReports() {
  try {
    const res=await agentsApi.getAllReports(50)
    if(res.code===200&&Array.isArray(res.data)) {
      const m=new Map(); for(const r of res.data) { const e=m.get(r.agent_id); if(!e||new Date(r.created_at)>new Date(e.created_at)) m.set(r.agent_id,r) }
      agentReports.value=Array.from(m.values())
    }
  } catch {} finally { rptLoading3.value=false }
}

async function handleExport() { exporting.value=true; try { const res=await memoryApi.getInfoPackage(); if(res.code===200&&res.data) { const b=new Blob([typeof res.data==="string"?res.data:JSON.stringify(res.data,null,2)],{type:"application/json"}); const u=URL.createObjectURL(b); const a=document.createElement("a"); a.href=u;a.download="aethel-info-package-"+new Date().toISOString().split("T")[0]+".json"; a.click(); URL.revokeObjectURL(u) } else alert("暂无画像可导出") } catch { alert("导出失败") } finally { exporting.value=false } }

async function handleImport(e) { const f=e.target.files?.[0]; if(!f) return; importMsg.value="导入中..."; try { const t=await f.text(); const res=await memoryApi.importInfoPackage(t); if(res.code===200) { importMsg.value="✅ 导入成功！"; loadProfile() } else importMsg.value="❌ "+(res.message||"导入失败") } catch { importMsg.value="❌ 文件格式错误" } setTimeout(()=>importMsg.value="",3000); if(fileInput.value) fileInput.value.value="" }

async function deleteAgentReport(r) { if(!confirm("确定删除？")) return; deletingId.value=r.report_id; try { await agentsApi.deleteReport(r.report_id); await loadAgentReports() } catch { alert("删除失败") } finally { deletingId.value=null } }

onMounted(()=>{loadProfile();loadReport();loadReports();loadAgentReports()})
</script>
