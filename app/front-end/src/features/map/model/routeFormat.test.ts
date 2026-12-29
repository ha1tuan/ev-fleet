import { describe, expect, it } from 'vitest'
import { routeSummary } from './routeFormat'
import type { RouteResponse } from './routeTypes'

const route = (change: Partial<RouteResponse> = {}): RouteResponse => ({
  distance_m: 4542.868,
  duration_s: 316.716,
  vehicle: 'car',
  points: [
    { lat: 21.028501, lng: 105.853875 },
    { lat: 21.0045, lng: 105.843 },
  ],
  bounds: { min_lat: 21.003031, min_lng: 105.84123, max_lat: 21.02895, max_lng: 105.855969 },
  ...change,
})

describe('dòng kết quả tìm đường', () => {
  it('km một chữ số thập phân, phút làm tròn, kèm tên loại xe', () => {
    expect(routeSummary(route())).toBe('4,5 km · 5 phút · ô tô')
  })

  it('nói rõ loại xe đã dùng, vì cùng quãng đường nhưng thời gian khác nhau', () => {
    expect(routeSummary(route({ duration_s: 351.903, vehicle: 'motorbike' }))).toBe('4,5 km · 6 phút · xe máy')
  })

  it('dưới một phút vẫn ghi 1 phút, không ghi 0 phút', () => {
    expect(routeSummary(route({ duration_s: 12 }))).toBe('4,5 km · 1 phút · ô tô')
  })

  it('không hiện mã kỹ thuật của loại xe', () => {
    expect(routeSummary(route({ vehicle: 'motorbike' }))).not.toContain('motorbike')
  })
})
