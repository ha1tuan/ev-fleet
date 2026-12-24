import { describe, expect, it } from 'vitest'
import { availability, byPressure, stationNote } from './stationText'
import type { Station, UnitStatus } from './types'

const make = (units: UnitStatus[], patch: Partial<Station> = {}): Station => ({
  id: 'S', name: 'Trạm', kind: 'charge', status: 'online', wait_s: 0, lat: 21, lng: 105,
  units: units.map((status, i) => ({ id: String(i), status })),
  ...patch,
})

describe('chữ hiển thị của trạm', () => {
  it('phân biệt còn chỗ, hết chỗ và ngừng hoạt động', () => {
    expect(availability(make(['free', 'charging']))).toEqual({ text: '1 trụ trống', tone: 'normal' })
    expect(availability(make(['free'], { kind: 'swap' })).text).toBe('1 pin sẵn sàng')
    expect(availability(make(['charging'])).tone).toBe('danger')
    expect(availability(make(['free'], { status: 'offline' })).tone).toBe('inactive')
  })
  it('ưu tiên báo thời gian chờ trước số trụ hỏng', () => {
    expect(stationNote(make(['fault'], { wait_s: 240 }))).toBe('Chờ khoảng 4 phút')
    expect(stationNote(make(['fault', 'free']))).toBe('1 trụ hỏng')
    expect(stationNote(make(['free']))).toBe('Không phải chờ')
  })
  it('đưa trạm ngừng và trạm ít chỗ lên đầu', () => {
    const offline = make(['fault'], { id: 'off', status: 'offline' })
    const full = make(['charging'], { id: 'full' })
    const free = make(['free'], { id: 'free' })
    expect([free, full, offline].sort(byPressure).map((s) => s.id)).toEqual(['off', 'full', 'free'])
  })
})
