import type { ScenarioEvent } from './types'

/**
 * Nhãn tiếng Việt của ba loại sự kiện đang có. Danh mục nằm ở database nên backend thêm
 * loại mới lúc nào cũng được; mã lạ thì hiện chính mã thay vì để trống ô.
 */
const EVENT_TYPE_LABELS: Record<string, string> = {
  station_down: 'Trạm hỏng',
  demand_surge: 'Nhu cầu đột biến',
  traffic_jam: 'Tắc đường',
}

export const eventTypeLabel = (code: string) => EVENT_TYPE_LABELS[code] ?? code

const magnitudeFormat = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 })

/** API trả `HH:MM:SS`; bảng chỉ cần giờ và phút. */
const clock = (time: string) => time.slice(0, 5)

export const formatTimeRange = (startsAt: string, endsAt: string) => `${clock(startsAt)} – ${clock(endsAt)}`

/** Sự kiện nhắm vào một trạm, hoặc nhân một hệ số lên một vùng. */
export function targetLabel(event: ScenarioEvent): string {
  if (event.event_type_code === 'station_down') return event.station_name ?? 'Một trạm'
  const area = event.ward_count > 0 ? `${event.ward_count} phường` : 'Theo vùng kịch bản'
  if (event.magnitude === null) return area
  return `${area}, hệ số ${magnitudeFormat.format(event.magnitude)}`
}
