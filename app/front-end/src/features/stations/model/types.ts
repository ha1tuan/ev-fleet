// Theo contracts/openapi.yaml.
export type StationKind = 'charging' | 'swap'
export type StationStatus = 'operational' | 'maintenance' | 'planned' | 'closed'

/** Đủ để gọi tên và đặt trạm lên bản đồ. */
export type StationRef = { id: string; name: string | null; kind: StationKind; lat: number; lng: number }

/** `free` và `charging` là số mô phỏng: cổng sạc với trạm sạc, viên pin với điểm đổi pin. */
export type StationListItem = StationRef & {
  status: StationStatus
  free: number
  charging: number
  distance_m: number | null
}

/** Trường không áp dụng cho loại trạm thì là null. */
export type StationDetail = StationRef & {
  status: StationStatus
  free: number
  charging: number
  car_chargers: number
  motorbike_chargers: number
  power_kw_min: number | null
  power_kw_max: number | null
  power_estimated: boolean
  ports_total: number | null
  ports_out_of_service: number | null
  batteries_total: number | null
  simulated: boolean
  simulated_at: string
}

import type { StationCategory } from './category'

export type { StationCategory }

export type StationPage = { items: StationListItem[]; page: number; page_size: number; total: number }

export type StationQuery = {
  categories?: StationCategory[]
  page?: number
  page_size?: number
  search?: string
  sort_by?: 'name' | 'free' | 'distance'
  sort_dir?: 'asc' | 'desc'
  kind?: StationKind
  vehicle_type?: 'car' | 'motorbike'
  has_free?: boolean
  near_lat?: number
  near_lng?: number
}
