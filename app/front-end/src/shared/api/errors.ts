import { isAxiosError, isCancel } from 'axios'

/** Lỗi khi gọi API. Rẽ nhánh theo `code`: mã của backend, hoặc NETWORK, BAD_RESPONSE, CANCELED, UNKNOWN. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly requestId?: string

  constructor(status: number, code: string, requestId?: string) {
    super(code)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.requestId = requestId
  }
}

type ErrorBody = { error?: { code?: unknown; request_id?: unknown } | null } | null | undefined

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error
  if (isCancel(error)) return new ApiError(0, 'CANCELED')
  if (!isAxiosError(error)) return new ApiError(0, 'UNKNOWN')
  if (!error.response) return new ApiError(0, 'NETWORK')
  const { status } = error.response
  const detail = (error.response.data as ErrorBody)?.error
  if (typeof detail?.code !== 'string') return new ApiError(status, 'UNKNOWN')
  return new ApiError(status, detail.code, typeof detail.request_id === 'string' ? detail.request_id : undefined)
}
