import { formatHour } from '@/shared/lib/format'
import type { DemandForecast } from './types'

export function demandSummary({ capacity, hours }: DemandForecast) {
  if (hours.length === 0) return 'Chưa có dự báo cho khoảng thời gian này.'
  const peak = hours.reduce((a, b) => (b.units_needed > a.units_needed ? b : a))
  const at = `${formatHour(peak.starts_at)} cần ${peak.units_needed} trụ`
  return peak.units_needed > capacity
    ? `${at}, thiếu ${peak.units_needed - capacity} trụ so với ${capacity} trụ đang chạy.`
    : `${at}, nằm trong ${capacity} trụ đang chạy.`
}
