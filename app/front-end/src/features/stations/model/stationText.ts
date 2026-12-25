import { formatNumber } from '@/shared/lib/format'
import type { StationDetail, StationKind, StationRef, StationStatus } from './types'

export const kindLabel: Record<StationKind, string> = { charging: 'Trạm sạc', swap: 'Điểm đổi pin' }

export const statusLabel: Record<StationStatus, string> = {
  operational: 'Đang hoạt động',
  maintenance: 'Bảo trì',
  planned: 'Sắp mở',
  closed: 'Đã đóng',
}

export const stationName = ({ name, kind }: Pick<StationRef, 'name' | 'kind'>) =>
  name?.trim() || `${kindLabel[kind]} chưa có tên`

type Occupancy = { status: StationStatus; free: number }
export type StationTone = 'normal' | 'danger' | 'inactive'

export const pinTone = ({ status, free }: Occupancy): StationTone =>
  status !== 'operational' ? 'inactive' : free === 0 ? 'danger' : 'normal'

export const pinText = ({ status, free }: Occupancy) =>
  status === 'operational' ? formatNumber(free) : statusLabel[status]

export function availability(station: Occupancy & { kind: StationKind }): { text: string; tone: StationTone } {
  const tone = pinTone(station)
  if (tone === 'inactive') return { text: statusLabel[station.status], tone }
  if (tone === 'danger') return { text: 'Hết chỗ', tone }
  const free = formatNumber(station.free)
  return { text: station.kind === 'swap' ? `${free} pin sẵn sàng` : `${free} cổng trống`, tone }
}

const kwFormat = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 })

export function powerText(
  station: Pick<StationDetail, 'power_kw_min' | 'power_kw_max' | 'power_estimated'>,
): string | null {
  const { power_kw_min: min, power_kw_max: max, power_estimated } = station
  if (min === null || max === null) return null
  const range = min === max ? kwFormat.format(min) : `${kwFormat.format(min)}–${kwFormat.format(max)}`
  return `${range} kW${power_estimated ? ' (ước tính)' : ''}`
}

type Fact = { label: string; value: string }

/** `equipment` là dữ liệu của trạm, `live` là số mô phỏng và trống khi trạm không hoạt động. */
export function stationFacts(station: StationDetail): { equipment: Fact[]; live: Fact[] } {
  const equipment: Fact[] = []
  const add = (label: string, count: number | null) => {
    if (count) equipment.push({ label, value: formatNumber(count) })
  }
  add('Trụ sạc ô tô', station.car_chargers)
  add('Trụ sạc xe máy', station.motorbike_chargers)
  const power = powerText(station)
  if (power) equipment.push({ label: 'Công suất mỗi trụ', value: power })
  add('Cổng ngừng hoạt động', station.ports_out_of_service)

  const [charging, free] = station.kind === 'swap' ? ['Pin đang sạc', 'Pin sẵn sàng'] : ['Cổng đang sạc', 'Cổng còn trống']
  const live =
    station.status === 'operational'
      ? [
          { label: charging, value: formatNumber(station.charging) },
          { label: free, value: formatNumber(station.free) },
        ]
      : []
  return { equipment, live }
}
