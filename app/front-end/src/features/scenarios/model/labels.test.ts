import { expect, it } from 'vitest'
import { eventTypeLabel, formatTimeRange, targetLabel } from './labels'
import type { ScenarioEvent } from './types'

const event = (over: Partial<ScenarioEvent> = {}): ScenarioEvent => ({
  id: 'e1',
  scenario_id: 's1',
  event_type_code: 'demand_surge',
  event_type_name: 'Nhu cầu đột biến',
  name: 'Tan ca',
  starts_at: '17:00:00',
  ends_at: '19:00:00',
  station_id: null,
  station_name: null,
  magnitude: 2,
  ward_count: 1,
  is_active: true,
  ...over,
})

it('nhãn loại sự kiện lấy theo mã', () => {
  expect(eventTypeLabel('station_down')).toBe('Trạm hỏng')
  expect(eventTypeLabel('demand_surge')).toBe('Nhu cầu đột biến')
  expect(eventTypeLabel('traffic_jam')).toBe('Tắc đường')
})

it('mã lạ thì hiện chính mã, backend thêm loại mới cũng không vỡ', () => {
  expect(eventTypeLabel('bao_lut')).toBe('bao_lut')
})

it('khung giờ cắt giây', () => {
  expect(formatTimeRange('07:00:00', '09:30:00')).toBe('07:00 – 09:30')
  expect(formatTimeRange('07:00', '09:30')).toBe('07:00 – 09:30')
})

it('mục tiêu là tên trạm với station_down', () => {
  const down = event({ event_type_code: 'station_down', station_name: 'Trạm A', magnitude: null, ward_count: 0 })
  expect(targetLabel(down)).toBe('Trạm A')
  // Trạm không có tên thì vẫn phải nói được điều gì đó.
  expect(targetLabel({ ...down, station_name: null })).toBe('Một trạm')
})

it('mục tiêu là số phường với demand_surge', () => {
  expect(targetLabel(event({ ward_count: 3 }))).toBe('3 phường, hệ số 2')
})

it('không phường nào thì ghi theo vùng kịch bản', () => {
  expect(targetLabel(event({ ward_count: 0 }))).toBe('Theo vùng kịch bản, hệ số 2')
})
