import { pinBands, slotFilters, type PinBand, type SlotFilter } from './mapFilters'

/** Bộ lọc của bản đồ nằm hết trên URL, để gửi link được. */
export type MapQuery = {
  /** Mức pin của xe. Bỏ trống là mọi mức. */
  pin?: PinBand
  /** Chỗ trống của trạm. Bỏ trống là mọi trạm. */
  slots?: SlotFilter
}

export function readMapQuery(params: URLSearchParams): MapQuery {
  const query: MapQuery = {}
  const pin = pinBands.find((band) => band.key === params.get('pin'))?.key
  const slots = slotFilters.find((slot) => slot.key === params.get('slots'))?.key
  if (pin) query.pin = pin
  if (slots) query.slots = slots
  return query
}

/** Link giữ nguyên bộ lọc còn lại, chỉ đổi phần được truyền vào. */
export function mapLink(query: MapQuery, change: Partial<MapQuery>) {
  const next = { ...query, ...change }
  const params = new URLSearchParams()
  if (next.pin) params.set('pin', next.pin)
  if (next.slots) params.set('slots', next.slots)
  const search = params.toString()
  return search ? `/map?${search}` : '/map'
}
