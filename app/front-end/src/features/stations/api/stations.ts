import { API_BASE, getJson, http } from '@/shared/api/client'
import type { StationCategory } from '../model/category'
import type {
  CreateStationBody,
  StationDetail,
  StationPage,
  StationQuery,
  StationStatus,
  UpdateStationBody,
} from '../model/types'

export const listStations = (query: StationQuery, signal?: AbortSignal) =>
  getJson<StationPage>('/stations', { params: query, signal })

export const getStation = (id: string, signal?: AbortSignal) =>
  getJson<StationDetail>(`/stations/${encodeURIComponent(id)}`, { signal })

/** MapLibre tự tải ô, cần địa chỉ đầy đủ. */
export const stationTilesUrl = (categories?: StationCategory[]) => {
  const base = `${location.origin}${API_BASE}/stations/tiles/{z}/{x}/{y}`
  // Lặp tham số cho từng nhóm, giống cách axios gửi danh sách.
  const filter = (categories ?? []).map((c) => `categories=${c}`).join('&')
  return filter ? `${base}?${filter}` : base
}

type IdResponse = { id: string }

export const createStation = (body: CreateStationBody) =>
  http.post<IdResponse>('/stations', body).then((response) => response.data)

export const updateStation = (id: string, body: UpdateStationBody) =>
  http.put<IdResponse>(`/stations/${encodeURIComponent(id)}`, body).then((response) => response.data)

/** Đổi riêng trạng thái, ví dụ đóng hoặc mở lại trạm. */
export const setStationStatus = (id: string, status: StationStatus) =>
  http
    .put<IdResponse>(`/stations/${encodeURIComponent(id)}/status`, { status })
    .then((response) => response.data)

/** Xóa mềm. Chưa có đăng nhập nên phải gửi kèm tên người xóa. */
export const deleteStation = (id: string, deletedBy: string) =>
  http
    .delete<IdResponse>(`/stations/${encodeURIComponent(id)}`, { params: { deleted_by: deletedBy } })
    .then((response) => response.data)
