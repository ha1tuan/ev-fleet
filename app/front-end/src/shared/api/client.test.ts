import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, describe, expect, it } from 'vitest'
import { getJson, http } from './client'

const original = http.defaults.adapter
afterEach(() => {
  http.defaults.adapter = original
})

let sent: InternalAxiosRequestConfig
const reply = (status: number, type: string, data: string): AxiosAdapter => async (config) => {
  sent = config
  const response = { status, data, statusText: '', headers: { 'content-type': type }, config }
  if (status >= 400) throw new AxiosError('hỏng', undefined, config, undefined, response)
  return response
}

describe('client', () => {
  it('gọi dưới /api/v1, có giới hạn thời gian và truyền tham số', async () => {
    http.defaults.adapter = reply(200, 'application/json', '{"total":3}')
    expect(await getJson('/stations', { params: { page: 2 } })).toEqual({ total: 3 })
    expect(sent).toMatchObject({ baseURL: '/api/v1', url: '/stations', timeout: 10_000, params: { page: 2 } })
  })
  it('trang HTML trả về với mã 200 là lỗi (quên đặt DEV_API_TARGET)', async () => {
    http.defaults.adapter = reply(200, 'text/html', '<!doctype html>')
    await expect(getJson('/stations')).rejects.toMatchObject({ code: 'BAD_RESPONSE' })
  })
  it('đổi lỗi của API sang ApiError', async () => {
    http.defaults.adapter = reply(
      404,
      'application/json',
      '{"error":{"code":"STATION_NOT_FOUND","message":"","request_id":"r"}}',
    )
    await expect(getJson('/stations/x')).rejects.toMatchObject({ status: 404, code: 'STATION_NOT_FOUND' })
  })
})
