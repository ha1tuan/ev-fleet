// DỮ LIỆU MẪU, không phải số liệu thật. Chỉ các file features/*/api được import.
// Khi backend có endpoint: đổi hàm trong features/*/api sang gọi API rồi xóa thư mục này.
import type { Account } from '@/features/account'
import type { DemandCell, DemandForecast } from '@/features/demand'
import type { Proposal } from '@/features/proposals'
import type { StationKind, StationRef } from '@/features/stations'
import type { Vehicle, VehicleType } from '@/features/vehicles'
import { distanceMeters, type LatLng } from '@/shared/lib/geo'
import { formatDistance, formatRange } from '@/shared/lib/format'
import { roadPoints } from './roadPoints'

export const mockAccount: Account = { name: 'Trần Minh Anh', role: 'Người vận hành' }

// Bộ sinh số cố định, để mỗi lần tải trang ra cùng một dữ liệu.
let seed = 20261224
const random = () => (seed = (seed * 16807) % 2147483647) / 2147483647
const gauss = () => Math.sqrt(-2 * Math.log(random())) * Math.cos(2 * Math.PI * random())
const digits = (n: number) => String(Math.floor(random() * 10 ** n)).padStart(n, '0')

// Trạm thật trong core.station. Đề xuất vẫn là dữ liệu mẫu.
const station = (id: string, name: string, kind: StationKind, lat: number, lng: number): StationRef => ({
  id, name, kind, lat, lng,
})
const royalCity = station(
  '9cc13794-2157-5910-99c4-b72af10d5d7a', 'Vinhomes Royal City - Hầm B3, QQ17', 'charging', 21.00234, 105.81516,
)
const baTrieu = station('0fba70d4-56f6-5f0b-8830-9effd2e50ca0', 'Vincom Center Bà Triệu', 'charging', 21.0114, 105.85002)
const timesCity = station('e40bd5f2-140b-58b9-98ae-1c0c7eb58c14', 'Vinmec Times City, hầm B2', 'charging', 20.99621, 105.8669)
const leDuan = station('c3886899-2111-5476-a687-3d3cbb8fd912', 'Lê Duẩn - Cửa Nam 01', 'swap', 21.02574, 105.84164)
const smartCity = station('14836109-edcc-5096-b7b8-b97af81cae5d', 'Vinhomes Smart City, phân khu S2', 'swap', 21.00716, 105.73837)
const myDinh = station('1121bdc6-370a-5f14-9777-4ecae19b936f', 'Trạm TĐP Đối diện bến xe Mỹ Đình 2', 'swap', 21.02775, 105.77941)
const giaLam = station(
  'f4319b1e-d91c-5744-a291-f5d2d644e7a2', 'Bến xe Gia Lâm, Ngô Gia Khảm, Long Biên, Hà Nội', 'charging', 21.04801, 105.87852,
)

const metersPerPct = { car: 3000, bike: 1500 }
const activities: Vehicle['activity'][] = ['on_trip', 'idle', 'on_trip', 'to_pickup']
export const mockVehicles: Vehicle[] = roadPoints.map(([lng, lat], i) => {
  const type: VehicleType = i % 16 < 5 ? 'bike' : 'car'
  const battery_pct = Math.max(5, Math.min(100, Math.round(59 + 22 * gauss())))
  const prefix = type === 'bike' ? '29AA' : ['29E', '30H', '30K'][i % 3]
  return {
    id: `V${i}`,
    type,
    plate: `${prefix}-${digits(3)}.${digits(2)}`,
    battery_pct,
    range_m: battery_pct * metersPerPct[type],
    activity: activities[i % 4],
    lat,
    lng,
  }
})

// Chọn xe cách trạm khoảng 2,2 km và hạ mức pin, để lời đề xuất khớp với bản đồ.
const taken = new Set<string>()
function pickVehicle(type: VehicleType, near: LatLng, battery_pct: number) {
  const gap = (v: Vehicle) => Math.abs(distanceMeters(v, near) - 2200)
  const vehicle = mockVehicles.filter((v) => v.type === type && !taken.has(v.id)).sort((a, b) => gap(a) - gap(b))[0]
  taken.add(vehicle.id)
  vehicle.battery_pct = battery_pct
  vehicle.range_m = battery_pct * metersPerPct[type]
  return vehicle
}
const inSeconds = (s: number) => new Date(Date.now() + s * 1000).toISOString()
const v1 = pickVehicle('car', royalCity, 8)
const v2 = pickVehicle('car', timesCity, 14)
const v3 = pickVehicle('bike', leDuan, 11)
const v4 = pickVehicle('car', giaLam, 17)
// Không nêu số chỗ trống hay thời gian chờ: sẽ lệch với số mô phỏng trên bản đồ.
const reach = (v: Vehicle, s: StationRef) =>
  `Xe còn ${v.battery_pct}% pin, đi được khoảng ${formatRange(v.range_m)}. ${s.name} cách ${formatDistance(distanceMeters(v, s))}.`

export const mockProposals: Proposal[] = [
  {
    id: 'P1', type: 'reserve', vehicle_id: v1.id, to_station: royalCity, unit_label: '03',
    reason: reach(v1, royalCity),
    source: 'ai', expires_at: inSeconds(372), status: 'pending',
  },
  {
    id: 'P2', type: 'redirect', vehicle_id: v2.id, from_station: baTrieu, to_station: timesCity,
    reason: reach(v2, timesCity),
    source: 'ai', expires_at: inSeconds(95), status: 'pending',
  },
  {
    id: 'P3', type: 'reserve', vehicle_id: v3.id, to_station: leDuan, unit_label: '07',
    reason: reach(v3, leDuan),
    source: 'template', expires_at: inSeconds(540), status: 'pending',
  },
  {
    id: 'P4', type: 'battery_transfer', from_station: smartCity, to_station: myDinh, battery_count: 6,
    reason: `Hai điểm đổi pin cách nhau ${formatDistance(distanceMeters(smartCity, myDinh))}.`,
    source: 'ai', expires_at: inSeconds(1260), status: 'pending',
  },
  {
    id: 'P5', type: 'reserve', vehicle_id: v4.id, to_station: giaLam, unit_label: '05',
    reason: reach(v4, giaLam),
    source: 'ai', expires_at: inSeconds(760), status: 'pending',
  },
]

const HOUR_MS = 3_600_000
const nextHour = Math.ceil(Date.now() / HOUR_MS) * HOUR_MS
const capacity = 98
export const mockForecast: DemandForecast = {
  capacity,
  hours: [0.78, 1.07, 1.16, 0.97, 0.82, 0.74].map((ratio, i) => ({
    starts_at: new Date(nextHour + i * HOUR_MS).toISOString(),
    units_needed: Math.round(capacity * ratio),
  })),
}

// Lưới lục giác vẽ tạm; bản thật nhận ô H3 từ backend.
const RADIUS_LAT = 0.0062
const RADIUS_LNG = RADIUS_LAT * 1.07
function demandLevel(center: LatLng): DemandCell['level'] | undefined {
  const score = mockVehicles.reduce(
    (sum, v) => sum + Math.exp(-((distanceMeters(v, center) / 1100) ** 2)) * (v.battery_pct < 40 ? 1.6 : 0.5),
    0,
  )
  if (score < 1.2) return undefined
  return score < 3 ? 1 : score < 6 ? 2 : score < 9 ? 3 : score < 12 ? 4 : 5
}
export const mockDemandCells: DemandCell[] = Array.from({ length: 15 }, (_, row) =>
  Array.from({ length: 20 }, (_, col) => {
    const lat = 20.955 + row * RADIUS_LAT * 1.5
    const lng = 105.725 + (col + (row % 2) / 2) * RADIUS_LNG * Math.sqrt(3)
    const level = demandLevel({ lat, lng })
    const boundary = Array.from({ length: 6 }, (_, i) => {
      const angle = (Math.PI / 3) * i + Math.PI / 6
      return { lat: lat + RADIUS_LAT * Math.sin(angle), lng: lng + RADIUS_LNG * Math.cos(angle) }
    })
    return level ? [{ id: `${row}-${col}`, level, boundary }] : []
  }).flat(),
).flat()
