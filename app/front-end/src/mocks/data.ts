// DỮ LIỆU MẪU, không phải số liệu thật. Chỉ các file features/*/api được import.
// Khi backend có endpoint: đổi hàm trong features/*/api sang gọi API rồi xóa thư mục này.
import type { Account } from '@/features/account'
import type { DemandCell, DemandForecast } from '@/features/demand'
import type { Proposal } from '@/features/proposals'
import type { Station, UnitStatus } from '@/features/stations'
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

const unitOrder: UnitStatus[] = ['charging', 'reserved', 'free', 'fault']
/** counts: số chỗ [đang sạc, giữ chỗ, trống, hỏng]. Tọa độ chỉ gần đúng. */
const station = (
  id: string,
  name: string,
  kind: Station['kind'],
  [lat, lng]: [number, number],
  counts: [number, number, number, number],
  wait_s = 0,
  status: Station['status'] = 'online',
): Station => ({
  id,
  name,
  kind,
  lat,
  lng,
  wait_s,
  status,
  units: unitOrder
    .flatMap((unit, i) => Array<UnitStatus>(counts[i]).fill(unit))
    .map((unit, i) => ({ id: `${id}-${i + 1}`, status: unit })),
})

export const mockStations: Station[] = [
  station('S01', 'Vincom Bà Triệu', 'charge', [21.0114, 105.8497], [10, 2, 0, 0], 1080),
  station('S02', 'Royal City', 'charge', [21.0031, 105.8155], [9, 2, 3, 0]),
  station('S03', 'Times City', 'charge', [20.9951, 105.8683], [8, 1, 5, 0]),
  station('S04', 'Vincom Nguyễn Chí Thanh', 'charge', [21.0231, 105.8096], [7, 2, 1, 0]),
  station('S05', 'Bến xe Mỹ Đình', 'swap', [21.0285, 105.7783], [9, 2, 1, 0], 360),
  station('S06', 'Ga Hà Nội', 'swap', [21.0245, 105.8412], [5, 1, 6, 0]),
  station('S07', 'Bến xe Giáp Bát', 'charge', [20.9806, 105.8413], [6, 1, 1, 2], 0, 'degraded'),
  station('S08', 'Lạc Long Quân', 'charge', [21.066, 105.812], [4, 0, 4, 0]),
  station('S09', 'Bến xe Gia Lâm', 'charge', [21.0487, 105.8785], [3, 1, 6, 0]),
  station('S10', 'Vincom Long Biên', 'charge', [21.0505, 105.916], [5, 1, 6, 0]),
  station('S11', 'Smart City', 'swap', [21.006, 105.738], [2, 0, 10, 0]),
  station('S12', 'Cầu Giấy', 'charge', [21.0345, 105.7945], [8, 1, 1, 0], 240),
  station('S13', 'Văn Quán', 'charge', [20.979, 105.789], [0, 0, 0, 8], 0, 'offline'),
  station('S14', 'Trần Khát Chân', 'swap', [21.0088, 105.8607], [4, 2, 6, 0]),
]
const [, royalCity, timesCity, , myDinh, gaHaNoi, , , giaLam, , smartCity] = mockStations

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
const v3 = pickVehicle('bike', gaHaNoi, 11)
const v4 = pickVehicle('car', giaLam, 17)
const reach = (v: Vehicle, s: Station) =>
  `Xe còn đi được khoảng ${formatRange(v.range_m)}. ${s.name} cách ${formatDistance(distanceMeters(v, s))}`

export const mockProposals: Proposal[] = [
  {
    id: 'P1', type: 'reserve', vehicle_id: v1.id, to_station_id: royalCity.id, unit_label: '12',
    reason: `${reach(v1, royalCity)} và còn 3 trụ trống.`,
    source: 'ai', expires_at: inSeconds(372), status: 'pending',
  },
  {
    id: 'P2', type: 'redirect', vehicle_id: v2.id, from_station_id: 'S01', to_station_id: timesCity.id,
    reason: `Vincom Bà Triệu hết trụ, phải chờ 18 phút. Times City cách ${formatDistance(distanceMeters(v2, timesCity))} và còn 5 trụ trống.`,
    source: 'ai', expires_at: inSeconds(95), status: 'pending',
  },
  {
    id: 'P3', type: 'reserve', vehicle_id: v3.id, to_station_id: gaHaNoi.id, unit_label: '07',
    reason: `${reach(v3, gaHaNoi)} và có 6 pin sẵn sàng.`,
    source: 'template', expires_at: inSeconds(540), status: 'pending',
  },
  {
    id: 'P4', type: 'battery_transfer', from_station_id: smartCity.id, to_station_id: myDinh.id, battery_count: 6,
    reason: 'Bến xe Mỹ Đình chỉ còn 1 pin sẵn sàng, Smart City đang có 10.',
    source: 'ai', expires_at: inSeconds(1260), status: 'pending',
  },
  {
    id: 'P5', type: 'reserve', vehicle_id: v4.id, to_station_id: giaLam.id, unit_label: '05',
    reason: `${reach(v4, giaLam)} và còn 6 trụ trống.`,
    source: 'ai', expires_at: inSeconds(760), status: 'pending',
  },
]

const HOUR_MS = 3_600_000
const nextHour = Math.ceil(Date.now() / HOUR_MS) * HOUR_MS
const capacity = mockStations
  .filter((s) => s.kind === 'charge')
  .reduce((sum, s) => sum + s.units.filter((u) => u.status !== 'fault').length, 0)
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
