import type { LatLngPoint } from './routeTypes'

/**
 * Đọc chuỗi `"vĩ độ,kinh độ"` người dùng gõ.
 *
 * Trả `undefined` thay vì ném lỗi, vì hàm này chạy trên mỗi lần gõ phím. Chỉ kiểm khoảng toàn
 * cầu: vùng bản đồ Hà Nội do backend và GraphHopper phán, chép khung bao đó vào đây sẽ làm mất
 * câu báo lỗi `ROUTE_POINT_OUT_OF_BOUNDS`.
 */
export function parsePoint(text: string): LatLngPoint | undefined {
  const parts = text.split(',')
  if (parts.length !== 2) return undefined
  // Number() chứ không parseFloat: parseFloat('21abc') trả 21 và nuốt mất lỗi gõ.
  const [lat, lng] = parts.map((part) => Number(part.trim()))
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return undefined
  // Chuỗi rỗng thành Number('') = 0, nên phải loại riêng.
  if (parts.some((part) => part.trim() === '')) return undefined
  if (lat < -90 || lat > 90 || lng < -180 || lng > 180) return undefined
  return { lat, lng }
}

const DIGITS = 6

/** Dựng chuỗi để điền vào ô nhập sau khi bấm lên bản đồ. */
export function formatPoint({ lat, lng }: LatLngPoint): string {
  return `${Number(lat.toFixed(DIGITS))},${Number(lng.toFixed(DIGITS))}`
}
