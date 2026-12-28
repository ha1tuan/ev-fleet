import { getJson, http } from '@/shared/api/client'
import type {
  CreateScenarioBody,
  ScenarioDetail,
  ScenarioPage,
  ScenarioQuery,
  UpdateScenarioBody,
} from '../model/types'

type IdResponse = { id: string }

export const listScenarios = (query: ScenarioQuery, signal?: AbortSignal) =>
  getJson<ScenarioPage>('/scenarios', { params: query, signal })

export const getScenario = (id: string, signal?: AbortSignal) =>
  getJson<ScenarioDetail>(`/scenarios/${encodeURIComponent(id)}`, { signal })

export const createScenario = (body: CreateScenarioBody) =>
  http.post<IdResponse>('/scenarios', body).then((response) => response.data)

export const updateScenario = (id: string, body: UpdateScenarioBody) =>
  http.put<IdResponse>(`/scenarios/${encodeURIComponent(id)}`, body).then((response) => response.data)

/** Bật hoặc tắt riêng kịch bản, không đụng các trường khác. */
export const setScenarioActive = (id: string, isActive: boolean) =>
  http
    .put<IdResponse>(`/scenarios/${encodeURIComponent(id)}/active`, { is_active: isActive })
    .then((response) => response.data)

/** Xóa hẳn, kéo theo số xe, vùng và mọi sự kiện của kịch bản. */
export const deleteScenario = (id: string) =>
  http.delete<IdResponse>(`/scenarios/${encodeURIComponent(id)}`).then((response) => response.data)
