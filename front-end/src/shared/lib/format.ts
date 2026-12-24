const TIME_ZONE = 'Asia/Ho_Chi_Minh'

const clockFormat = new Intl.DateTimeFormat('vi-VN', { timeZone: TIME_ZONE, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const dateFormat = new Intl.DateTimeFormat('vi-VN', { timeZone: TIME_ZONE, day: '2-digit', month: '2-digit', year: 'numeric' })
const hourFormat = new Intl.DateTimeFormat('en-GB', { timeZone: TIME_ZONE, hour: 'numeric', hourCycle: 'h23' })
const kmFormat = new Intl.NumberFormat('vi-VN', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
const integerFormat = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 })

export const formatClock = (iso: string) => clockFormat.format(new Date(iso))
export const formatDate = (iso: string) => dateFormat.format(new Date(iso))
export const formatHour = (iso: string) => `${Number(hourFormat.format(new Date(iso)))} giờ`
export const formatNumber = (value: number) => integerFormat.format(value)
export const formatDistance = (meters: number) => `${kmFormat.format(meters / 1000)} km`
export const formatRange = (meters: number) => `${integerFormat.format(meters / 1000)} km`
export const formatMinutes = (seconds: number) => `${integerFormat.format(Math.ceil(seconds / 60))} phút`

/** Thời gian còn lại dạng phút:giây, không xuống dưới 00:00. */
export function formatCountdown(ms: number) {
  const total = Math.max(0, Math.floor(ms / 1000))
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`
}
