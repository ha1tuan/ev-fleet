import { getJson, http } from '@/shared/api/client'
import type {
  CreateScenarioEventBody,
  ScenarioEventDetail,
  ScenarioEventPage,
  ScenarioEventQuery,
  UpdateScenarioEventBody,
} from '../model/types'

type IdResponse = { id: string }

export const listScenarioEvents = (query: ScenarioEventQuery, signal?: AbortSignal) =>
  getJson<ScenarioEventPage>('/scenario-events', { params: query, signal })

export const getScenarioEvent = (id: string, signal?: AbortSignal) =>
  getJson<ScenarioEventDetail>(`/scenario-events/${encodeURIComponent(id)}`, { signal })

export const createScenarioEvent = (body: CreateScenarioEventBody) =>
  http.post<IdResponse>('/scenario-events', body).then((response) => response.data)

export const updateScenarioEvent = (id: string, body: UpdateScenarioEventBody) =>
  http
    .put<IdResponse>(`/scenario-events/${encodeURIComponent(id)}`, body)
    .then((response) => response.data)

export const deleteScenarioEvent = (id: string) =>
  http.delete<IdResponse>(`/scenario-events/${encodeURIComponent(id)}`).then((response) => response.data)
