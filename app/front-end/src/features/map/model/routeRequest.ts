import { parsePoint } from './latLng'
import type { MapQuery } from './mapQuery'
import type { RouteQuery } from './routeTypes'

/** Lý do không gọi được API dù người dùng đã nhập đủ hai điểm. */
export type RouteIssue = 'same-point'

/**
 * Lý do để nói ra, hoặc `undefined` khi chưa đủ dữ liệu để kết luận gì.
 *
 * Tách khỏi `routeRequestOf` vì "chưa đủ hai điểm" và "hai điểm trùng nhau" là hai chuyện
 * khác nhau: cái sau phải hiện thành câu, nếu không nút khóa mà không ai biết vì sao.
 */
export function routeIssueOf(query: MapQuery): RouteIssue | undefined {
  const from = query.start ? parsePoint(query.start) : undefined
  const to = query.end ? parsePoint(query.end) : undefined
  if (!from || !to) return undefined
  return from.lat === to.lat && from.lng === to.lng ? 'same-point' : undefined
}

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
  if (routeIssueOf(query)) return undefined
  return { start, end, vehicle }
}
