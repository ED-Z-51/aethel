/** 获取本地时区的 YYYY-MM-DD 日期字符串（避免 toISOString 的 UTC 偏差） */
export function getLocalDateStr(date) {
  const d = date || new Date()
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, "0")
  const day = String(d.getDate()).padStart(2, "0")
  return y + "-" + m + "-" + day
}
