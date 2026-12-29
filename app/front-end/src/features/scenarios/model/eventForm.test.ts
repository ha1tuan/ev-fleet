import { describe, expect, it } from 'vitest'
import { emptyEventForm, eventBodyOf, eventFormOf, eventValuesOf, fieldsFor, validateEventForm } from './eventForm'
import type { ScenarioEventDetail } from './types'

const detail: ScenarioEventDetail = {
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
  params: {},
  ward_ids: ['w1'],
  is_active: true,
}

it('station_down hiện ô chọn trạm, ẩn hệ số và phường', () => {
  expect(fieldsFor('station_down')).toEqual({ station: true, magnitude: false, wards: false })
})

it('demand_surge hiện hệ số và phường, ẩn ô chọn trạm', () => {
  expect(fieldsFor('demand_surge')).toEqual({ station: false, magnitude: true, wards: true })
})

it('traffic_jam giống demand_surge', () => {
  expect(fieldsFor('traffic_jam')).toEqual(fieldsFor('demand_surge'))
})

it('loại lạ thì hiện hết, backend thêm loại mới cũng không khóa người dùng', () => {
  expect(fieldsFor('bao_lut')).toEqual({ station: true, magnitude: true, wards: true })
})

it('form rỗng gắn sẵn kịch bản và khung giờ mặc định', () => {
  const form = emptyEventForm('s1')
  expect(form.scenario_id).toBe('s1')
  expect(form.starts_at).toBe('07:00')
  expect(form.is_active).toBe(true)
})

it('eventFormOf cắt giây của khung giờ', () => {
  const form = eventFormOf(detail)
  expect(form.starts_at).toBe('17:00')
  expect(form.ends_at).toBe('19:00')
  expect(form.magnitude).toBe('2')
  expect(form.ward_ids).toEqual(['w1'])
})

it('station_down thiếu trạm bị chặn', () => {
  const form = { ...eventFormOf(detail), event_type_code: 'station_down', station_id: '' }
  expect(validateEventForm(form)).toContain('trạm')
})

it('demand_surge thiếu hệ số bị chặn', () => {
  expect(validateEventForm({ ...eventFormOf(detail), magnitude: '' })).toContain('Hệ số')
})

it('hệ số bằng 0 hoặc âm bị chặn', () => {
  expect(validateEventForm({ ...eventFormOf(detail), magnitude: '0' })).toContain('Hệ số')
  expect(validateEventForm({ ...eventFormOf(detail), magnitude: '-2' })).toContain('Hệ số')
})

it('giờ kết thúc không sau giờ bắt đầu bị chặn, kèm lời khuyên tách sự kiện', () => {
  const same = validateEventForm({ ...eventFormOf(detail), starts_at: '07:00', ends_at: '07:00' })
  expect(same).toContain('tách')
  expect(validateEventForm({ ...eventFormOf(detail), starts_at: '23:00', ends_at: '01:00' })).toContain('tách')
})

it('form hợp lệ trả null', () => {
  expect(validateEventForm(eventFormOf(detail))).toBeNull()
})

it('eventBodyOf xóa trường không thuộc loại', () => {
  const down = eventBodyOf({
    ...eventFormOf(detail),
    event_type_code: 'station_down',
    station_id: 'st1',
    magnitude: '2',
    ward_ids: ['w1'],
  })
  // Đổi loại xong lưu thì hệ số và phường cũ không được gửi theo.
  expect(down.station_id).toBe('st1')
  expect(down.magnitude).toBeNull()
  expect(down.ward_ids).toEqual([])

  const surge = eventBodyOf({ ...eventFormOf(detail), station_id: 'st1' })
  expect(surge.station_id).toBeNull()
  expect(surge.magnitude).toBe(2)
  expect(surge.ends_at).toBe('19:00')
})

it('tên để trống thì gửi null', () => {
  expect(eventBodyOf({ ...eventFormOf(detail), name: '  ' }).name).toBeNull()
})

describe('eventValuesOf', () => {
  const base = emptyEventForm('s1')

  it('ô hệ số để trống của antd trả null, phải thành chuỗi rỗng', () => {
    const form = eventValuesOf(base, { magnitude: null, name: undefined, ward_ids: undefined })
    expect(form.magnitude).toBe('')
    expect(form.name).toBe('')
    expect(form.ward_ids).toEqual([])
  })

  it('giữ nguyên giờ và loại người dùng vừa chọn', () => {
    const form = eventValuesOf(base, {
      event_type_code: 'station_down',
      starts_at: '17:00',
      ends_at: '19:00',
      station_id: 'st-1',
    })
    expect(form.event_type_code).toBe('station_down')
    expect(form.starts_at).toBe('17:00')
    expect(eventBodyOf(form).station_id).toBe('st-1')
  })
})
