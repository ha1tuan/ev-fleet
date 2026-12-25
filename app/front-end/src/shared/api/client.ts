import axios, { isCancel } from 'axios'
import { ApiError, toApiError } from './errors'

export const API_BASE = '/api/v1'

export const http = axios.create({ baseURL: API_BASE, timeout: 10_000 })
http.interceptors.response.use(undefined, (error: unknown) =>
  Promise.reject(isCancel(error) ? error : toApiError(error)),
)

type Options = { params?: object; signal?: AbortSignal }

export async function getJson<T>(path: string, options: Options = {}): Promise<T> {
  const response = await http.get<T>(path, options)
  // Chưa đặt DEV_API_TARGET thì Vite trả trang HTML với mã 200.
  if (!String(response.headers['content-type']).includes('application/json')) {
    throw new ApiError(response.status, 'BAD_RESPONSE')
  }
  return response.data
}
