import { batteryBands, type BatteryBand } from '@/features/vehicles'

/** Bộ lọc và mục đang chọn nằm hết trên URL, để gửi link được. */
export type MapQuery = {
  tab: 'stations' | 'vehicles'
  band?: BatteryBand
  q?: string
  station?: string
  vehicle?: string
  proposal?: string
}

export function readMapQuery(params: URLSearchParams): MapQuery {
  const get = (key: string) => params.get(key) || undefined
  return {
    tab: params.get('tab') === 'vehicles' ? 'vehicles' : 'stations',
    band: batteryBands.find((b) => b.key === params.get('band'))?.key,
    q: get('q'),
    station: get('station'),
    vehicle: get('vehicle'),
    proposal: get('proposal'),
  }
}

/** Link giữ nguyên bộ lọc, chỉ đổi phần được truyền vào. Chọn mục mới thì bỏ mục đang chọn. */
export function mapLink(query: MapQuery, change: Partial<MapQuery>) {
  const next = { ...query, station: undefined, vehicle: undefined, proposal: undefined, ...change }
  const params = new URLSearchParams()
  if (next.tab === 'vehicles') params.set('tab', 'vehicles')
  for (const key of ['band', 'q', 'station', 'vehicle', 'proposal'] as const) {
    const value = next[key]
    if (value) params.set(key, value)
  }
  const search = params.toString()
  return search ? `/map?${search}` : '/map'
}

export const matches = (text: string, q = '') => text.toLocaleLowerCase('vi').includes(q.trim().toLocaleLowerCase('vi'))
