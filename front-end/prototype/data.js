// DỮ LIỆU MẪU cho prototype. Không phải số liệu thật; backend chưa có endpoint nào.
import { roadPoints } from './road-points.js'

let seed = 20261224
const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647
const gauss = () => Math.sqrt(-2 * Math.log(rnd())) * Math.cos(2 * Math.PI * rnd())
const digits = (n) => String(Math.floor(rnd() * 10 ** n)).padStart(n, '0')

export const bands = [
  { key: 'low', from: 0, to: 20, label: 'Dưới 20%', hint: 'Cần sạc ngay' },
  { key: 'mid', from: 20, to: 40, label: '20 đến 40%', hint: 'Nên xếp lịch sạc' },
  { key: 'ok', from: 40, to: 101, label: 'Từ 40% trở lên', hint: 'Đủ pin để chạy tiếp' },
]
export const bandOf = (level) => bands.find((b) => level >= b.from && level < b.to).key

// units: số chỗ [đang dùng, giữ chỗ, trống, hỏng]
const station = (id, name, kind, lat, lng, units, wait = 0, status = 'online') => ({
  id, name, kind, lat, lng, wait, status,
  units: ['used', 'reserved', 'free', 'fault'].flatMap((s, i) => Array(units[i]).fill(s)),
})
export const stations = [
  station('S01', 'Vincom Bà Triệu', 'charge', 21.0114, 105.8497, [10, 2, 0, 0], 18),
  station('S02', 'Royal City', 'charge', 21.0031, 105.8155, [9, 2, 3, 0]),
  station('S03', 'Times City', 'charge', 20.9951, 105.8683, [8, 1, 5, 0]),
  station('S04', 'Vincom Nguyễn Chí Thanh', 'charge', 21.0231, 105.8096, [7, 2, 1, 0]),
  station('S05', 'Bến xe Mỹ Đình', 'swap', 21.0285, 105.7783, [9, 2, 1, 0], 6),
  station('S06', 'Ga Hà Nội', 'swap', 21.0245, 105.8412, [5, 1, 6, 0]),
  station('S07', 'Bến xe Giáp Bát', 'charge', 20.9806, 105.8413, [6, 1, 1, 2], 0, 'degraded'),
  station('S08', 'Lạc Long Quân', 'charge', 21.066, 105.812, [4, 0, 4, 0]),
  station('S09', 'Bến xe Gia Lâm', 'charge', 21.0487, 105.8785, [3, 1, 6, 0]),
  station('S10', 'Vincom Long Biên', 'charge', 21.0505, 105.916, [5, 1, 6, 0]),
  station('S11', 'Smart City', 'swap', 21.006, 105.738, [2, 0, 10, 0]),
  station('S12', 'Cầu Giấy', 'charge', 21.0345, 105.7945, [8, 1, 1, 0], 4),
  station('S13', 'Văn Quán', 'charge', 20.979, 105.789, [0, 0, 0, 8], 0, 'offline'),
  station('S14', 'Trần Khát Chân', 'swap', 21.0088, 105.8607, [4, 2, 6, 0]),
]
export const stationById = Object.fromEntries(stations.map((s) => [s.id, s]))
export const unitCount = (s, state) => s.units.filter((u) => u === state).length

const activity = ['Đang chở khách', 'Đang rảnh', 'Đang chở khách', 'Đang đến điểm đón']
export const vehicles = roadPoints.map(([lng, lat], i) => {
  const type = i % 16 < 5 ? 'bike' : 'car'
  const level = Math.max(5, Math.min(100, Math.round(59 + 22 * gauss())))
  return {
    id: `V${i}`, type, level, lat, lng,
    plate: type === 'car' ? `${['29E', '30H', '30K'][i % 3]}-${digits(3)}.${digits(2)}` : `29AA-${digits(3)}.${digits(2)}`,
    activity: activity[i % 4],
    rangeKm: Math.round(level * (type === 'car' ? 3 : 1.5)),
  }
})

export const distanceKm = (a, b) =>
  Math.hypot((a.lng - b.lng) * 103.9, (a.lat - b.lat) * 111.2)

// Chọn xe quanh trạm để câu chữ của đề xuất khớp với vị trí trên bản đồ.
const taken = new Set()
const pick = (type, target, level) => {
  const v = vehicles
    .filter((x) => x.type === type && !taken.has(x.id))
    .sort((a, b) => Math.abs(distanceKm(a, target) - 2.2) - Math.abs(distanceKm(b, target) - 2.2))[0]
  taken.add(v.id)
  v.level = level
  v.rangeKm = Math.round(level * (type === 'car' ? 3 : 1.5))
  return v
}
const S = stationById
const km = (a, b) => `${distanceKm(a, b).toFixed(1).replace('.', ',')} km`
const now = Date.now()

const v1 = pick('car', S.S02, 8)
const v2 = pick('car', S.S03, 14)
const v3 = pick('bike', S.S06, 11)
const v4 = pick('car', S.S09, 17)
export const proposals = [
  {
    id: 'P1', type: 'reserve', vehicle: v1, to: S.S02, source: 'ai', expiresAt: now + 372e3,
    title: `Đưa xe ${v1.plate} đến Royal City, giữ trụ 12`,
    reason: `Xe còn đi được khoảng ${v1.rangeKm} km. Royal City cách ${km(v1, S.S02)} và còn 3 trụ trống.`,
    approve: 'Duyệt và giữ trụ 12', done: 'Đã giữ trụ 12 tại Royal City',
  },
  {
    id: 'P2', type: 'redirect', vehicle: v2, to: S.S03, source: 'ai', expiresAt: now + 95e3,
    title: `Chuyển xe ${v2.plate} từ Vincom Bà Triệu sang Times City`,
    reason: `Vincom Bà Triệu hết trụ, phải chờ 18 phút. Times City cách ${km(v2, S.S03)} và còn 5 trụ trống.`,
    approve: 'Duyệt và đổi trạm', done: 'Đã đổi trạm sang Times City',
  },
  {
    id: 'P3', type: 'reserve', vehicle: v3, to: S.S06, source: 'template', expiresAt: now + 540e3,
    title: `Đưa xe ${v3.plate} đến Ga Hà Nội đổi pin, giữ ngăn 07`,
    reason: `Xe còn đi được khoảng ${v3.rangeKm} km. Ga Hà Nội cách ${km(v3, S.S06)} và có 6 pin sẵn sàng.`,
    approve: 'Duyệt và giữ ngăn 07', done: 'Đã giữ ngăn 07 tại Ga Hà Nội',
  },
  {
    id: 'P4', type: 'battery_transfer', from: S.S11, to: S.S05, source: 'ai', expiresAt: now + 1260e3,
    title: 'Chuyển 6 pin đã sạc từ Smart City đến Bến xe Mỹ Đình',
    reason: 'Bến xe Mỹ Đình chỉ còn 1 pin sẵn sàng, Smart City đang có 10.',
    approve: 'Duyệt và chuyển 6 pin', done: 'Đã tạo lệnh chuyển 6 pin',
  },
  {
    id: 'P5', type: 'reserve', vehicle: v4, to: S.S09, source: 'ai', expiresAt: now + 760e3,
    title: `Đưa xe ${v4.plate} đến Bến xe Gia Lâm, giữ trụ 05`,
    reason: `Xe còn đi được khoảng ${v4.rangeKm} km. Bến xe Gia Lâm cách ${km(v4, S.S09)} và còn 6 trụ trống.`,
    approve: 'Duyệt và giữ trụ 05', done: 'Đã giữ trụ 05 tại Bến xe Gia Lâm',
  },
].map((p) => ({ ...p, status: 'pending' }))

const chargeStations = stations.filter((s) => s.kind === 'charge')
export const capacity = chargeStations.reduce((n, s) => n + s.units.length - unitCount(s, 'fault'), 0)
export const demand = [0.78, 1.07, 1.16, 0.97, 0.82, 0.74].map((r, i) => ({
  hour: `${11 + i} giờ`, need: Math.round(capacity * r),
}))
