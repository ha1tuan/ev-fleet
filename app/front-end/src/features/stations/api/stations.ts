import { API_BASE, getJson } from '@/shared/api/client'
import type { StationDetail, StationPage, StationQuery } from '../model/types'

export const listStations = (query: StationQuery, signal?: AbortSignal) =>
  getJson<StationPage>('/stations', { params: query, signal })

export const getStation = (id: string, signal?: AbortSignal) =>
  getJson<StationDetail>(`/stations/${encodeURIComponent(id)}`, { signal })

/** MapLibre tự tải ô, cần địa chỉ đầy đủ. */
export const stationTilesUrl = () => `${location.origin}${API_BASE}/stations/tiles/{z}/{x}/{y}`
