import { describe, expect, it } from 'vitest'
import { availability, pinText, pinTone, powerText, stationFacts, stationName, statusLabel } from './stationText'
import type { StationDetail } from './types'

const detail = (patch: Partial<StationDetail> = {}): StationDetail => ({
  id: 'A', name: 'Trạm A', kind: 'charging', status: 'operational', lat: 21, lng: 105, free: 166, charging: 90,
  address: 'Số 1 Lê Phụng Hiểu', operator: 'Green SM', opening_hours: '24/7',
  car_chargers: 128, motorbike_chargers: 0, power_kw_min: 60, power_kw_max: 60, power_estimated: true,
  ports_total: 256, ports_out_of_service: 0, batteries_total: null,
  simulated: true, simulated_at: '2026-12-24T11:10:00Z', ...patch,
})
const swap = detail({
  kind: 'swap', free: 9, charging: 3, car_chargers: 0, power_kw_min: null, power_kw_max: null, power_estimated: false,
  ports_total: null, ports_out_of_service: null, batteries_total: 12,
})
const labels = (d: StationDetail) => {
  const { equipment, live } = stationFacts(d)
  return [...equipment, ...live].map((fact) => `${fact.label}: ${fact.value}`)
}

describe('chữ hiển thị của trạm', () => {
  it('chữ trên ghim: số chỗ trống, hoặc trạng thái khi không hoạt động', () => {
    expect(pinText({ status: 'operational', free: 3 })).toBe('3')
    expect(pinText({ status: 'operational', free: 0 })).toBe('0')
    expect(pinText({ status: 'operational', free: 1234 })).toBe('1.234')
    expect(pinText({ status: 'maintenance', free: 0 })).toBe('Bảo trì')
    expect(pinText({ status: 'planned', free: 0 })).toBe('Sắp mở')
    expect(pinText({ status: 'closed', free: 0 })).toBe('Đã đóng')
  })
  it('màu: hết chỗ khác với ngừng hoạt động', () => {
    expect(pinTone({ status: 'operational', free: 3 })).toBe('normal')
    expect(pinTone({ status: 'operational', free: 0 })).toBe('danger')
    expect(pinTone({ status: 'maintenance', free: 0 })).toBe('inactive')
  })
  it('số chỗ trống theo loại trạm', () => {
    const at = { status: 'operational', free: 3 } as const
    expect(availability({ kind: 'charging', ...at })).toEqual({ text: '3 cổng trống', tone: 'normal' })
    expect(availability({ kind: 'swap', status: 'operational', free: 9 }).text).toBe('9 pin sẵn sàng')
    expect(availability({ kind: 'charging', status: 'operational', free: 0 })).toEqual({ text: 'Hết chỗ', tone: 'danger' })
    expect(availability({ kind: 'charging', status: 'maintenance', free: 0 })).toEqual({
      text: statusLabel.maintenance, tone: 'inactive',
    })
  })
  it('trạm không có tên, hoặc tên chỉ có khoảng trắng', () => {
    expect(stationName({ name: 'Trạm A', kind: 'charging' })).toBe('Trạm A')
    expect(stationName({ name: null, kind: 'charging' })).toBe('Trạm sạc chưa có tên')
    expect(stationName({ name: ' ', kind: 'swap' })).toBe('Điểm đổi pin chưa có tên')
  })
  it('công suất một mức, nhiều mức, ước tính', () => {
    expect(powerText({ power_kw_min: 60, power_kw_max: 60, power_estimated: true })).toBe('60 kW (ước tính)')
    expect(powerText({ power_kw_min: 60, power_kw_max: 120, power_estimated: false })).toBe('60–120 kW')
    expect(powerText({ power_kw_min: 2.5, power_kw_max: 2.5, power_estimated: false })).toBe('2,5 kW')
    expect(powerText({ power_kw_min: null, power_kw_max: null, power_estimated: false })).toBeNull()
  })
})

describe('các dòng trong khung chi tiết', () => {
  it('trạm sạc: ẩn loại trụ không có', () => {
    expect(labels(detail())).toEqual([
      'Trụ sạc ô tô: 128',
      'Công suất mỗi trụ: 60 kW (ước tính)',
      'Cổng đang sạc: 90',
      'Cổng còn trống: 166',
    ])
    expect(labels(detail({ car_chargers: 0, motorbike_chargers: 2 }))[0]).toBe('Trụ sạc xe máy: 2')
  })
  it('có cổng ngừng thì thêm dòng', () => {
    expect(labels(detail({ ports_out_of_service: 1 }))).toContain('Cổng ngừng hoạt động: 1')
  })
  it('trạm không hoạt động thì không có số đang sạc và còn trống', () => {
    const facts = stationFacts(detail({ status: 'maintenance', free: 0, charging: 0, ports_out_of_service: 4 }))
    expect(facts.live).toEqual([])
    expect(facts.equipment.map((fact) => fact.label)).toContain('Trụ sạc ô tô')
  })
  it('điểm đổi pin', () => {
    expect(labels(swap)).toEqual(['Pin đang sạc: 3', 'Pin sẵn sàng: 9'])
  })
})
