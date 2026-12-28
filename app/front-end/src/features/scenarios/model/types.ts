// Theo contracts/openapi.yaml. Giữ nguyên snake_case của API.

/** Số xe của một loại trong kịch bản, đã kèm nhãn tiếng Việt. */
export type VehicleCount = { vehicle_type_code: string; vehicle_type_name: string; vehicle_count: number }

/** Một dòng trong bảng kịch bản. */
export type Scenario = {
  id: string
  code: string
  name: string
  context_code: string
  context_name: string
  trip_count: number
  vehicle_total: number
  /** 0 nghĩa là cả Hà Nội. */
  ward_count: number
  event_count: number
  is_active: boolean
  updated_at: string
}

/** Chi tiết không lặp `vehicle_total` và `ward_count`: tính được từ hai mảng dưới đây. */
export type ScenarioDetail = {
  id: string
  code: string
  name: string
  description: string | null
  context_code: string
  context_name: string
  trip_count: number
  event_count: number
  is_active: boolean
  vehicle_counts: VehicleCount[]
  ward_ids: string[]
  created_at: string
  updated_at: string
}

export type ScenarioPage = { items: Scenario[]; page: number; page_size: number; total: number }

export type ScenarioQuery = {
  page?: number
  page_size?: number
  search?: string
  sort_by?: 'name' | 'trip_count' | 'updated_at'
  sort_dir?: 'asc' | 'desc'
  context_code?: string
  is_active?: boolean
}

export type VehicleCountBody = { vehicle_type_code: string; vehicle_count: number }

export type CreateScenarioBody = {
  code: string
  name: string
  description: string | null
  context_code: string
  trip_count: number
  is_active: boolean
  vehicle_counts: VehicleCountBody[]
  /** Mảng rỗng nghĩa là cả Hà Nội. */
  ward_ids: string[]
}

/** Sửa ghi lại toàn bộ, kể cả mã, nên cùng trường với thêm. */
export type UpdateScenarioBody = CreateScenarioBody

/**
 * `starts_at` và `ends_at` là giờ trong ngày theo giờ Hà Nội, dạng `HH:MM:SS`, **không phải
 * mốc RFC 3339 UTC** như các trường thời gian khác. Đừng đưa vào `new Date()`.
 */
export type ScenarioEvent = {
  id: string
  scenario_id: string
  event_type_code: string
  event_type_name: string
  name: string | null
  starts_at: string
  ends_at: string
  station_id: string | null
  station_name: string | null
  magnitude: number | null
  /** 0 nghĩa là theo vùng của kịch bản. */
  ward_count: number
  is_active: boolean
}

export type ScenarioEventDetail = Omit<ScenarioEvent, 'ward_count'> & {
  params: Record<string, unknown>
  ward_ids: string[]
}

export type ScenarioEventPage = { items: ScenarioEvent[]; page: number; page_size: number; total: number }

export type ScenarioEventQuery = {
  scenario_id: string
  page?: number
  page_size?: number
  search?: string
  sort_by?: 'starts_at' | 'event_type_code'
  sort_dir?: 'asc' | 'desc'
}

export type CreateScenarioEventBody = {
  scenario_id: string
  event_type_code: string
  name: string | null
  /** Nhận `HH:MM` hoặc `HH:MM:SS`. */
  starts_at: string
  ends_at: string
  station_id: string | null
  magnitude: number | null
  params: Record<string, unknown>
  /** Mảng rỗng nghĩa là theo vùng của kịch bản. */
  ward_ids: string[]
  is_active: boolean
}

export type UpdateScenarioEventBody = CreateScenarioEventBody
