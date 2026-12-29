import { parsePoint } from './latLng'
import type { MapQuery } from './mapQuery'
import type { RouteQuery } from './routeTypes'

/**
 * Request tìm đường ứng với URL hiện tại, hoặc `undefined` khi chưa đủ điều kiện gọi API.
 *
 * Tách khỏi `useRoute` để kiểm được bằng test thuần: điều kiện gọi là phần dễ sai nhất.
 * Hai điểm trùng nhau bị chặn ngay tại đây, không để backend phải trả 400.
 */
export function routeRequestOf(query: MapQuery): RouteQuery | undefined {
  const { start, end, vehicle } = query
  if (!start || !end) return undefined
  const from = parsePoint(start)
  const to = parsePoint(end)
  if (!from || !to) return undefined
  if (from.lat === to.lat && from.lng === to.lng) return undefined
  return { start, end, vehicle }
}
