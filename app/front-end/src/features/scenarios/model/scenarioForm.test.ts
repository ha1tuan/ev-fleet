import { describe, expect, it } from 'vitest'
import { bodyOf, codeOf, emptyForm, formOf, formValuesOf, validateForm } from './scenarioForm'
import type { ScenarioDetail } from './types'

const detail: ScenarioDetail = {
  id: 's1',
  code: 'kb_mua',
  name: 'Ngày mưa',
  description: 'Mưa cả ngày',
  context_code: 'rain',
  context_name: 'Trời mưa',
  trip_count: 12000,
  event_count: 2,
  is_active: true,
  vehicle_counts: [
    { vehicle_type_code: 'car', vehicle_type_name: 'Xe ô tô', vehicle_count: 150 },
    { vehicle_type_code: 'motorbike', vehicle_type_name: 'Xe máy', vehicle_count: 600 },
  ],
  ward_ids: ['w1', 'w2'],
  created_at: '2026-12-01T00:00:00Z',
  updated_at: '2026-12-28T03:00:00Z',
}

it('form rỗng có bối cảnh trống và không phường nào', () => {
  const form = emptyForm()
  expect(form.context_code).toBe('')
  expect(form.ward_ids).toEqual([])
  expect(form.is_active).toBe(false)
})

it('formOf giữ đủ số xe từng loại và ward_ids', () => {
  const form = formOf(detail)
  expect(form.code).toBe('kb_mua')
  expect(form.trip_count).toBe('12000')
  expect(form.counts).toEqual({ car: '150', motorbike: '600' })
  expect(form.ward_ids).toEqual(['w1', 'w2'])
  expect(form.description).toBe('Mưa cả ngày')
})

it('bodyOf bỏ loại xe có số 0 hoặc để trống', () => {
  const form = { ...formOf(detail), counts: { car: '150', motorbike: '0', swap: '' } }
  expect(bodyOf(form).vehicle_counts).toEqual([{ vehicle_type_code: 'car', vehicle_count: 150 }])
})

it('bodyOf giữ mảng phường rỗng, vì rỗng nghĩa là cả Hà Nội', () => {
  const body = bodyOf({ ...formOf(detail), ward_ids: [] })
  expect(body.ward_ids).toEqual([])
  expect(body.description).toBe('Mưa cả ngày')
})

it('mô tả để trống thì gửi null chứ không gửi chuỗi rỗng', () => {
  expect(bodyOf({ ...formOf(detail), description: '   ' }).description).toBeNull()
})

it('mã sai định dạng bị chặn', () => {
  const form = formOf(detail)
  expect(validateForm({ ...form, code: 'Kich Ban' })).toContain('Mã')
  expect(validateForm({ ...form, code: '1abc' })).toContain('Mã')
  expect(validateForm({ ...form, code: '' })).toContain('Mã')
  expect(validateForm({ ...form, code: 'kb_2' })).toBeNull()
})

it('số cuốc âm hoặc không phải số bị chặn', () => {
  const form = formOf(detail)
  expect(validateForm({ ...form, trip_count: '-5' })).toContain('Số cuốc')
  expect(validateForm({ ...form, trip_count: 'abc' })).toContain('Số cuốc')
  expect(validateForm({ ...form, trip_count: '0' })).toBeNull()
})

it('số xe âm bị chặn', () => {
  expect(validateForm({ ...formOf(detail), counts: { car: '-1' } })).toContain('Số xe')
})

it('thiếu tên hoặc thiếu bối cảnh bị chặn', () => {
  const form = formOf(detail)
  expect(validateForm({ ...form, name: '  ' })).toContain('tên')
  expect(validateForm({ ...form, context_code: '' })).toContain('bối cảnh')
})

it('form hợp lệ trả null', () => {
  expect(validateForm(formOf(detail))).toBeNull()
})

describe('codeOf', () => {
  it('bỏ dấu và đổi khoảng trắng thành gạch dưới', () => {
    expect(codeOf('Ngày mưa cao điểm')).toBe('ngay_mua_cao_diem')
  })

  it('bỏ ký tự lạ, không để hai gạch dưới liền nhau', () => {
    expect(codeOf('Lễ 2/9 — nội đô!')).toBe('le_2_9_noi_do')
  })

  it('tên bắt đầu bằng số thì thêm tiền tố chữ, vì backend bắt mã mở đầu bằng chữ cái', () => {
    expect(codeOf('30 Tết')).toBe('kb_30_tet')
  })

  it('tên trống hoặc toàn ký tự lạ thì không đoán bừa', () => {
    expect(codeOf('   ')).toBe('')
    expect(codeOf('!!!')).toBe('')
  })

  it('cắt còn 50 ký tự và không để lại gạch dưới ở cuối', () => {
    const code = codeOf('a'.repeat(48) + ' xyz')
    expect(code).toHaveLength(48)
    expect(code.endsWith('_')).toBe(false)
  })
})

describe('formValuesOf', () => {
  const base = emptyForm()

  it('ô số để trống của antd trả null, phải thành chuỗi rỗng chứ không làm vỡ bodyOf', () => {
    const form = formValuesOf(base, {
      name: 'Ngày mưa',
      code: 'ngay_mua',
      context_code: 'rain',
      trip_count: null,
      description: undefined,
      counts: { car: null, motorbike: '120' },
      ward_ids: undefined,
    })
    expect(form.trip_count).toBe('')
    expect(form.description).toBe('')
    expect(form.counts).toEqual({ car: '', motorbike: '120' })
    expect(form.ward_ids).toEqual([])
    expect(bodyOf(form).vehicle_counts).toEqual([
      { vehicle_type_code: 'motorbike', vehicle_count: 120 },
    ])
  })

  it('giữ nguyên giá trị người dùng đã nhập', () => {
    const form = formValuesOf(base, { name: ' Ngày mưa ', trip_count: '8000', is_active: true })
    expect(form.name).toBe(' Ngày mưa ')
    expect(form.trip_count).toBe('8000')
    expect(form.is_active).toBe(true)
  })
})
