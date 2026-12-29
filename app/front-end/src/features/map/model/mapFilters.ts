/**
 * Bộ lọc riêng của bản đồ. Mức pin ở đây chia 0–30–60, khác ba mức màu của hệ thiết kế
 * (20–40 trong `features/vehicles/model/battery.ts`): màu ghim vẫn theo hệ, chỉ bộ lọc dùng mức này.
 */
export type PinBand = 'low' | 'mid' | 'high'

export const PIN_LOW_PCT = 30
export const PIN_MID_PCT = 60

export const pinBands: { key: PinBand; label: string }[] = [
  { key: 'low', label: `Dưới ${PIN_LOW_PCT}%` },
  { key: 'mid', label: `${PIN_LOW_PCT} đến ${PIN_MID_PCT}%` },
  { key: 'high', label: `Từ ${PIN_MID_PCT}% trở lên` },
]

export const pinBandOf = (pct: number): PinBand =>
  pct < PIN_LOW_PCT ? 'low' : pct < PIN_MID_PCT ? 'mid' : 'high'

/** Chỗ trống của trạm. Số chỗ trống là số mô phỏng, đổi mỗi 10 phút. */
export type SlotFilter = 'free' | 'full'

export const slotFilters: { key: SlotFilter; label: string }[] = [
  { key: 'free', label: 'Còn chỗ' },
  { key: 'full', label: 'Hết chỗ' },
]
