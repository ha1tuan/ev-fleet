import { formatMinutes } from '@/shared/lib/format'
import type { Station, StationKind, UnitStatus } from './types'

export const kindLabel: Record<StationKind, string> = { charge: 'Trạm sạc', swap: 'Tủ đổi pin' }

export const unitLabel: Record<StationKind, Record<UnitStatus, string>> = {
  charge: { charging: 'Đang sạc', reserved: 'Đã giữ chỗ', free: 'Trống', fault: 'Hỏng' },
  swap: { charging: 'Pin đang sạc', reserved: 'Đã giữ', free: 'Pin sẵn sàng', fault: 'Hỏng' },
}

export const countUnits = (station: Station, status: UnitStatus) =>
  station.units.filter((unit) => unit.status === status).length

export type Availability = { text: string; tone: 'normal' | 'danger' | 'inactive' }

export function availability(station: Station): Availability {
  if (station.status === 'offline') return { text: 'Ngừng hoạt động', tone: 'inactive' }
  const free = countUnits(station, 'free')
  if (free === 0) return { text: 'Hết chỗ', tone: 'danger' }
  return { text: station.kind === 'swap' ? `${free} pin sẵn sàng` : `${free} trụ trống`, tone: 'normal' }
}

export function stationNote(station: Station) {
  const fault = countUnits(station, 'fault')
  if (station.status === 'offline') return 'Không nhận xe'
  if (station.wait_s > 0) return `Chờ khoảng ${formatMinutes(station.wait_s)}`
  if (fault > 0) return `${fault} ${station.kind === 'swap' ? 'ngăn' : 'trụ'} hỏng`
  return 'Không phải chờ'
}

/** Trạm ngừng hoạt động lên đầu, sau đó đến trạm còn ít chỗ nhất. */
export function byPressure(a: Station, b: Station) {
  const score = (s: Station) => (s.status === 'offline' ? -1 : countUnits(s, 'free') / Math.max(1, s.units.length))
  return score(a) - score(b)
}
