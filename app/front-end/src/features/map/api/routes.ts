import { getJson } from '@/shared/api/client'
import type { RouteQuery, RouteResponse } from '../model/routeTypes'

/** Tên hàm theo `operationId` của hợp đồng. */
export const getRoute = (query: RouteQuery, signal?: AbortSignal) =>
  getJson<RouteResponse>('/routes', { params: query, signal })
