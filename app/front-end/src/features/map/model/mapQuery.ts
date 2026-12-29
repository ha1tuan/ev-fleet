import { parsePoint } from './latLng'
import { pinBands, slotFilters, type PinBand, type SlotFilter } from './mapFilters'
import { routeVehicles, type RouteVehicle } from './routeTypes'

/** Bộ lọc và tuyến đường của bản đồ nằm hết trên URL, để gửi link được. */
export type MapQuery = {
  /** Mức pin của xe. Bỏ trống là mọi mức. */
  pin?: PinBand
  /** Chỗ trống của trạm. Bỏ trống là mọi trạm. */
  slots?: SlotFilter
  /** Điểm đi, dạng `"vĩ độ,kinh độ"`. Bỏ trống là chưa nhập. */
  start?: string
  /** Điểm đến, dạng `"vĩ độ,kinh độ"`. Bỏ trống là chưa nhập. */
  end?: string
  /** Loại xe để tính đường. Luôn có giá trị; `car` là mặc định. */
  vehicle: RouteVehicle
}

const DEFAULT_VEHICLE: RouteVehicle = 'car'

/** Tọa độ sai dạng trên URL coi như chưa nhập, không để nó đi tiếp vào API. */
function readPoint(params: URLSearchParams, name: string) {
  const text = params.get(name)
  return text && parsePoint(text) ? text : undefined
}

export function readMapQuery(params: URLSearchParams): MapQuery {
  const query: MapQuery = { vehicle: DEFAULT_VEHICLE }
  const pin = pinBands.find((band) => band.key === params.get('pin'))?.key
  const slots = slotFilters.find((slot) => slot.key === params.get('slots'))?.key
  const start = readPoint(params, 'start')
  const end = readPoint(params, 'end')
  const vehicle = routeVehicles.find((name) => name === params.get('vehicle'))
  if (pin) query.pin = pin
  if (slots) query.slots = slots
  if (start) query.start = start
  if (end) query.end = end
  if (vehicle) query.vehicle = vehicle
  return query
}

/** Link giữ nguyên phần còn lại, chỉ đổi phần được truyền vào. */
export function mapLink(query: MapQuery, change: Partial<MapQuery>) {
  const next = { ...query, ...change }
  const params = new URLSearchParams()
  if (next.pin) params.set('pin', next.pin)
  if (next.slots) params.set('slots', next.slots)
  if (next.start) params.set('start', next.start)
  if (next.end) params.set('end', next.end)
  // car là mặc định nên không cần nằm trên URL.
  if (next.vehicle && next.vehicle !== DEFAULT_VEHICLE) params.set('vehicle', next.vehicle)
  const search = params.toString()
  return search ? `/map?${search}` : '/map'
}
