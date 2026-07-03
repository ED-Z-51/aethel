/** 获取本地时区的 YYYY-MM-DD 日期字符串（避免 toISOString 的 UTC 偏差） */
export function getLocalDateStr(date) {
  const d = date || new Date()
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, "0")
  const day = String(d.getDate()).padStart(2, "0")
  return y + "-" + m + "-" + day
}

/** 播放番茄钟结束铃声：三声 "叮叮叮"（Web Audio API，无需外部文件） */
export function playTimerBell() {
  try {
    const ctx = new (window.AudioContext || window.webkitAudioContext)()
    const now = ctx.currentTime

    // 三声叮，每声 800Hz 正弦波，持续 120ms，间隔 200ms
    for (let i = 0; i < 3; i++) {
      const t = now + i * 0.32
      const osc = ctx.createOscillator()
      const gain = ctx.createGain()
      osc.type = "sine"
      osc.frequency.value = 880
      gain.gain.setValueAtTime(0.3, t)
      gain.gain.exponentialRampToValueAtTime(0.01, t + 0.12)
      osc.connect(gain)
      gain.connect(ctx.destination)
      osc.start(t)
      osc.stop(t + 0.12)
    }
  } catch {
    // 静默失败：浏览器不支持 Web Audio 或用户未交互
  }
}
