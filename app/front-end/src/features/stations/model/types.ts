// Kiểu tạm cho dữ liệu mẫu: contracts/openapi.yaml chưa có schema. Đổi theo hợp đồng khi có.
export type StationKind = 'charge' | 'swap'
export type StationStatus = 'online' | 'degraded' | 'offline'
export type UnitStatus = 'charging' | 'reserved' | 'free' | 'fault'

export type Station = {
  id: string
  name: string
  kind: StationKind
  status: StationStatus
  wait_s: number
  units: { id: string; status: UnitStatus }[]
  lat: number
  lng: number
}
