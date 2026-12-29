import { describe, expect, it } from 'vitest'
import { ApiError } from '@/shared/api/errors'
import { routeErrorMessage } from './routeMessage'

describe('câu báo lỗi khi tìm đường', () => {
  it.each([
    ['ROUTE_POINT_OUT_OF_BOUNDS', /ngoài/i],
    ['ROUTE_POINT_NOT_SNAPPED', /đường/i],
    ['ROUTE_NOT_FOUND', /không có đường/i],
    ['ROUTE_ENGINE_UNAVAILABLE', /dịch vụ/i],
    ['INVALID_REQUEST', /tọa độ/i],
  ])('đổi %s sang câu tiếng Việt', (code, pattern) => {
    expect(routeErrorMessage(new ApiError(400, code))).toMatch(pattern)
  })

  it('nhắc đúng thứ tự vĩ độ, kinh độ khi điểm ngoài vùng', () => {
    // Gõ ngược `105.85,21.02` là nguyên nhân hay gặp nhất của lỗi này.
    expect(routeErrorMessage(new ApiError(400, 'ROUTE_POINT_OUT_OF_BOUNDS'))).toMatch(/vĩ độ/i)
  })

  it('mã lạ thì hiện câu chung kèm request_id', () => {
    expect(routeErrorMessage(new ApiError(500, 'WHAT', 'abc-123'))).toContain('abc-123')
  })

  it('mã lạ không có request_id thì vẫn ra câu đọc được', () => {
    expect(routeErrorMessage(new ApiError(500, 'WHAT'))).toBeTruthy()
  })

  it('lỗi không phải ApiError vẫn ra câu đọc được', () => {
    expect(routeErrorMessage(new Error('boom'))).toBeTruthy()
  })

  it('mất mạng có câu riêng', () => {
    expect(routeErrorMessage(new ApiError(0, 'NETWORK'))).toMatch(/kết nối/i)
  })
})
