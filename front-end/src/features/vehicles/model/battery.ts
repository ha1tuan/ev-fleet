export type BatteryBand = 'low' | 'mid' | 'ok'

// Ngưỡng tạm đặt trên giao diện; chuyển sang lấy từ API ngưỡng cảnh báo khi có.
export const LOW_PCT = 20
export const MID_PCT = 40

export const batteryBands: { key: BatteryBand; label: string; hint: string }[] = [
  { key: 'low', label: `Dưới ${LOW_PCT}%`, hint: 'Cần sạc ngay' },
  { key: 'mid', label: `${LOW_PCT} đến ${MID_PCT}%`, hint: 'Nên xếp lịch sạc' },
  { key: 'ok', label: `Từ ${MID_PCT}% trở lên`, hint: 'Đủ pin để chạy tiếp' },
]

export const batteryBand = (pct: number): BatteryBand => (pct < LOW_PCT ? 'low' : pct < MID_PCT ? 'mid' : 'ok')

export const batteryFill: Record<BatteryBand, string> = {
  low: 'fill-battery-low',
  mid: 'fill-battery-mid',
  ok: 'fill-battery-ok',
}
