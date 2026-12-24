import { describe, expect, it } from 'vitest'
import { formatClock, formatCountdown, formatDate, formatDistance, formatHour, formatMinutes, formatRange } from './format'

describe('định dạng', () => {
  it('đổi giờ UTC sang giờ Việt Nam, kể cả khi sang ngày mới', () => {
    expect(formatClock('2026-12-23T17:05:00Z')).toBe('00:05')
    expect(formatDate('2026-12-23T17:05:00Z')).toBe('24/12/2026')
    expect(formatHour('2026-12-24T04:00:00Z')).toBe('11 giờ')
    expect(formatHour('2026-12-23T17:00:00Z')).toBe('0 giờ')
  })
  it('đổi mét sang km với dấu phẩy thập phân', () => {
    expect(formatDistance(2249)).toBe('2,2 km')
    expect(formatRange(24_000)).toBe('24 km')
  })
  it('làm tròn lên phút chờ', () => {
    expect(formatMinutes(1080)).toBe('18 phút')
    expect(formatMinutes(61)).toBe('2 phút')
  })
  it('đồng hồ đếm ngược không xuống dưới 0', () => {
    expect(formatCountdown(95_400)).toBe('01:35')
    expect(formatCountdown(-5000)).toBe('00:00')
  })
})
