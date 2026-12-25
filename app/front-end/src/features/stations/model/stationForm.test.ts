import { expect, it } from 'vitest'
import { findGroup } from './adminQuery'
import { emptyForm, formOf, toCreateBody, toUpdateBody, validate, type StationForm } from './stationForm'
import type { StationDetail } from './types'

const car = findGroup('car')!
const swap = findGroup('swap')!
const form = (patch: Partial<StationForm> = {}): StationForm => ({ ...emptyForm(), name: 'Trạm A', ...patch })

it('tên trống, tọa độ sai thì báo lỗi theo từng trường', () => {
  expect(validate(form({ name: '   ' }), car, true).name).toBe('Nhập tên trạm')
  expect(validate(form({ name: 'x'.repeat(101) }), car, true).name).toBe('Tên dài quá 100 ký tự')
  expect(validate(form({ lat: '91' }), car, true).lat).toBe('Vĩ độ từ -90 đến 90')
  expect(validate(form({ lng: 'abc' }), car, true).lng).toBe('Kinh độ từ -180 đến 180')
  expect(validate(form({ lat: '' }), car, true).lat).toBeDefined()
  expect(validate(form(), car, true)).toEqual({})
})

it('thêm trạm sạc đòi trụ, thêm điểm đổi pin đòi tủ', () => {
  expect(validate(form({ port_count: '0' }), car, true).port_count).toBe('Số cổng từ 1 đến 100')
  expect(validate(form({ power_kw: '0' }), car, true).power_kw).toBe('Công suất từ 1 đến 1000 kW')
  expect(validate(form({ battery_type: '' }), swap, true).battery_type).toBe('Nhập loại pin')
  expect(validate(form({ slot_count: '1.5' }), swap, true).slot_count).toBe('Số ngăn từ 1 đến 100')
  // Sửa thì không đụng tới thiết bị, nên trường thiết bị sai cũng không chặn.
  expect(validate(form({ port_count: '0', battery_type: '' }), car, false)).toEqual({})
})

it('thân gửi lên chỉ khai thiết bị của đúng loại trạm', () => {
  expect(toCreateBody(form({ power_kw: '60', port_count: '4' }), car)).toMatchObject({
    kind: 'charging',
    vehicle_type: 'car',
    power_kw: 60,
    port_count: 4,
    slot_count: null,
    battery_type: null,
  })
  expect(toCreateBody(form({ slot_count: '12', battery_type: 'LFP-48V' }), swap)).toMatchObject({
    kind: 'swap',
    vehicle_type: null,
    power_kw: null,
    port_count: null,
    slot_count: 12,
    battery_type: 'LFP-48V',
  })
})

it('ô để trống gửi lên thành null, không phải chuỗi rỗng', () => {
  expect(toUpdateBody(form({ address: '  ', operator: '', opening_hours: ' 24/7 ' }))).toMatchObject({
    address: null,
    operator: null,
    opening_hours: '24/7',
  })
})

it('điền form từ trạm đang có', () => {
  const station = {
    id: 'A',
    name: 'Trạm A',
    kind: 'charging',
    status: 'closed',
    lat: 21.5,
    lng: 105.5,
    address: null,
    operator: 'Green SM',
    opening_hours: null,
  } as StationDetail
  expect(formOf(station)).toMatchObject({
    name: 'Trạm A',
    status: 'closed',
    address: '',
    operator: 'Green SM',
    opening_hours: '',
    lat: '21.5',
    lng: '105.5',
  })
})
