import { routeVehicleLabel, type RouteResponse } from './routeTypes'

const M_PER_KM = 1000
const S_PER_MIN = 60

const km = new Intl.NumberFormat('vi-VN', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
const whole = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 })

/** Một dòng: quãng đường, thời gian, loại xe. Loại xe phải có, vì ô tô và xe máy cho số khác nhau. */
export function routeSummary(route: RouteResponse): string {
  // Dưới 30 giây vẫn làm tròn lên 1 phút: "0 phút" đọc như chưa tính xong.
  const minutes = Math.max(1, Math.round(route.duration_s / S_PER_MIN))
  const distance = km.format(route.distance_m / M_PER_KM)
  return `${distance} km · ${whole.format(minutes)} phút · ${routeVehicleLabel[route.vehicle]}`
}
