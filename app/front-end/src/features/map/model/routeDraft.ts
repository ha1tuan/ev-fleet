import type { MapQuery } from './mapQuery'
import type { RouteVehicle } from './routeTypes'

/** Ba ô của bảng tìm đường, dạng chuỗi như người dùng nhìn thấy. */
export type RouteFields = { start: string; end: string; vehicle: RouteVehicle }

/** `url` là giá trị đã chép từ URL lần gần nhất, `typed` là thứ đang hiện trong ô nhập. */
export type RouteDraft = { url: RouteFields; typed: RouteFields }

export const fieldsOf = (query: MapQuery): RouteFields => ({
  start: query.start ?? '',
  end: query.end ?? '',
  vehicle: query.vehicle,
})

export const draftOf = (url: RouteFields): RouteDraft => ({ url, typed: url })

const same = (a: RouteFields, b: RouteFields) =>
  a.start === b.start && a.end === b.end && a.vehicle === b.vehicle

/**
 * Chép lại từ URL từng ô một, chỉ ô nào URL vừa đổi.
 *
 * Chép cả ba ô sẽ xóa mất chữ người dùng gõ tay ở ô kia khi họ bấm bản đồ chọn ô này.
 * URL không đổi thì trả lại đúng object cũ, để nơi gọi biết là không cần `setState`.
 */
export function syncDraft(draft: RouteDraft, url: RouteFields): RouteDraft {
  if (same(draft.url, url)) return draft
  return {
    url,
    typed: {
      start: draft.url.start === url.start ? draft.typed.start : url.start,
      end: draft.url.end === url.end ? draft.typed.end : url.end,
      vehicle: draft.url.vehicle === url.vehicle ? draft.typed.vehicle : url.vehicle,
    },
  }
}
