/**
 * Kiểu của `GET /routes`, chép từ `contracts/openapi.yaml`. Giữ snake_case như hợp đồng.
 *
 * Tên là `RouteVehicle` chứ không `VehicleType`: `features/vehicles` đã có `VehicleType` với
 * tập giá trị khác (`'car' | 'bike'`), trùng tên sẽ che mất lỗi khi truyền nhầm giá trị.
 */

export type RouteVehicle = 'car' | 'motorbike'

export const routeVehicles: RouteVehicle[] = ['car', 'motorbike']

/** Nhãn tiếng Việt để hiện lên màn hình. Không hiện mã kỹ thuật. */
export const routeVehicleLabel: Record<RouteVehicle, string> = {
  car: 'ô tô',
  motorbike: 'xe máy',
}

export type LatLngPoint = {
  lat: number
  lng: number
}

export type RouteBounds = {
  min_lat: number
  min_lng: number
  max_lat: number
  max_lng: number
}

export type RouteResponse = {
  /** Mét. */
  distance_m: number
  /** Giây, khi đường thông thoáng. GraphHopper không có mô hình giao thông. */
  duration_s: number
  vehicle: RouteVehicle
  /** Hình dạng đường, từ điểm đi tới điểm đến. Ít nhất hai điểm. */
  points: LatLngPoint[]
  bounds: RouteBounds
}

/** Ba tham số query. `start` và `end` ở dạng chuỗi `"vĩ độ,kinh độ"` đúng như hợp đồng. */
export type RouteQuery = {
  start: string
  end: string
  vehicle: RouteVehicle
}
