import { toApiError, type ApiError } from './errors'

export type Result<T> = { ok: true; data: T } | { ok: false; error: ApiError }

/** Không bao giờ reject. Loader trả về cái này để API lỗi không thay cả trang bằng trang lỗi. */
export const toResult = <T>(promise: Promise<T>): Promise<Result<T>> =>
  promise.then(
    (data) => ({ ok: true, data }),
    (error: unknown) => ({ ok: false, error: toApiError(error) }),
  )
