import { ALL_CATEGORIES, type StationCategory } from '@/features/stations'
import { batteryBands, type BatteryBand } from '@/features/vehicles'
import type { LatLng } from '@/shared/lib/geo'

export const MAX_PAGES = 10

/** Bộ lọc và mục đang chọn nằm hết trên URL, để gửi link được. */
export type MapQuery = {
  tab: 'stations' | 'vehicles'
  band?: BatteryBand
  q?: string
  /** Biển số đang tìm. Chỉ tab Xe dùng: bản đồ không tra cứu trạm theo tên. */
  at?: LatLng
  /** Nhóm trạm đang xem. Đủ ba nhóm là không lọc, rỗng là không hiện trạm nào. */
  categories: StationCategory[]
  /** Số trang danh sách trạm đang mở. */
  pages: number
  station?: string
  vehicle?: string
  proposal?: string
}

function readAt(value: string | null): LatLng | undefined {
  const match = /^(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)$/.exec(value ?? '')
  if (!match) return undefined
  const [lat, lng] = [Number(match[1]), Number(match[2])]
  return Math.abs(lat) <= 90 && Math.abs(lng) <= 180 ? { lat, lng } : undefined
}

function readCategories(value: string | null): StationCategory[] {
  if (value === null) return ALL_CATEGORIES
  const chosen = value.split(',')
  return ALL_CATEGORIES.filter((key) => chosen.includes(key))
}

function readPages(value: string | null) {
  const pages = Number(value)
  return Number.isInteger(pages) && pages > 1 ? Math.min(pages, MAX_PAGES) : 1
}

export function readMapQuery(params: URLSearchParams): MapQuery {
  const get = (key: string) => params.get(key) || undefined
  return {
    tab: params.get('tab') === 'vehicles' ? 'vehicles' : 'stations',
    band: batteryBands.find((b) => b.key === params.get('band'))?.key,
    q: params.get('tab') === 'vehicles' ? get('q') : undefined,
    at: readAt(params.get('at')),
    categories: readCategories(params.get('cat')),
    pages: readPages(params.get('pages')),
    station: get('station'),
    vehicle: get('vehicle'),
    proposal: get('proposal'),
  }
}

/** Link giữ nguyên bộ lọc, chỉ đổi phần được truyền vào. Chọn mục mới thì bỏ mục đang chọn. */
export function mapLink(query: MapQuery, change: Partial<MapQuery>) {
  const next = { ...query, station: undefined, vehicle: undefined, proposal: undefined, ...change }
  if (next.tab !== 'stations') next.at = undefined
  if (next.tab === 'stations') next.q = undefined
  // Danh sách khác đi thì mở lại từ trang đầu.
  if (next.tab !== query.tab || next.q !== query.q || next.at !== query.at || next.categories !== query.categories)
    next.pages = change.pages ?? 1
  const params = new URLSearchParams()
  if (next.tab === 'vehicles') params.set('tab', 'vehicles')
  for (const key of ['band', 'q'] as const) {
    const value = next[key]
    if (value) params.set(key, value)
  }
  if (next.at) params.set('at', `${next.at.lat},${next.at.lng}`)
  if (next.categories.length !== ALL_CATEGORIES.length) params.set('cat', next.categories.join(','))
  if (next.pages > 1) params.set('pages', String(next.pages))
  for (const key of ['station', 'vehicle', 'proposal'] as const) {
    const value = next[key]
    if (value) params.set(key, value)
  }
  const search = params.toString()
  return search ? `/map?${search}` : '/map'
}

export const matches = (text: string, q = '') => text.toLocaleLowerCase('vi').includes(q.trim().toLocaleLowerCase('vi'))
