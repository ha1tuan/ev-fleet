// Kiểu tạm cho dữ liệu mẫu: contracts/openapi.yaml chưa có schema. Đổi theo hợp đồng khi có.
export type VehicleType = 'car' | 'bike'
export type VehicleActivity = 'on_trip' | 'idle' | 'to_pickup'

export type Vehicle = {
  id: string
  type: VehicleType
  plate: string
  battery_pct: number
  range_m: number
  activity: VehicleActivity
  lat: number
  lng: number
}
