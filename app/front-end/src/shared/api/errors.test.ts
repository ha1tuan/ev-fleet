import { AxiosError, AxiosHeaders, CanceledError, type AxiosResponse } from 'axios'
import { describe, expect, it } from 'vitest'
import { ApiError, toApiError } from './errors'
import { toResult } from './result'

const failed = (status: number, data: unknown) => {
  const config = { headers: new AxiosHeaders() }
  const response: AxiosResponse = { status, data, statusText: '', headers: {}, config }
  return new AxiosError('hỏng', undefined, config, undefined, response)
}

describe('đổi lỗi API', () => {
  it('giữ mã và mã request khi lỗi đúng dạng chung', () => {
    const error = toApiError(
      failed(404, { error: { code: 'STATION_NOT_FOUND', message: 'x', request_id: 'r1' } }),
    )
    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 404, code: 'STATION_NOT_FOUND', requestId: 'r1' })
  })
  it('không có phản hồi là lỗi mạng', () => {
    expect(toApiError(new AxiosError('Network Error'))).toMatchObject({ status: 0, code: 'NETWORK' })
  })
  it('thân lỗi lạ hoặc trống là lỗi chưa biết', () => {
    for (const body of ['', undefined, null, '<html>', { error: 'x' }, { error: null }]) {
      expect(toApiError(failed(500, body))).toMatchObject({ status: 500, code: 'UNKNOWN' })
    }
    expect(toApiError(new TypeError('x'))).toMatchObject({ status: 0, code: 'UNKNOWN' })
  })
  it('phân biệt request đã hủy, giữ nguyên ApiError', () => {
    expect(toApiError(new CanceledError()).code).toBe('CANCELED')
    const error = new ApiError(400, 'INVALID_REQUEST')
    expect(toApiError(error)).toBe(error)
  })
})

it('toResult không bao giờ reject', async () => {
  expect(await toResult(Promise.resolve(1))).toEqual({ ok: true, data: 1 })
  expect(await toResult(Promise.reject(new AxiosError('x')))).toMatchObject({ ok: false, error: { code: 'NETWORK' } })
})
