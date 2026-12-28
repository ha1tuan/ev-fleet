import type { CreateScenarioBody, ScenarioDetail } from './types'

const CODE_PATTERN = /^[a-z][a-z0-9_]*$/
const MAX_TRIP_COUNT = 10_000_000

/** Giá trị trên form. Số là chuỗi vì input trả chuỗi. */
export type ScenarioForm = {
  code: string
  name: string
  description: string
  context_code: string
  trip_count: string
  is_active: boolean
  /** Số xe theo mã loại xe, ví dụ `{ car: '150' }`. Để trống hoặc 0 là không có loại đó. */
  counts: Record<string, string>
  /** Mảng rỗng nghĩa là cả Hà Nội. */
  ward_ids: string[]
}

export const emptyForm = (): ScenarioForm => ({
  code: '',
  name: '',
  description: '',
  context_code: '',
  trip_count: '10000',
  is_active: false,
  counts: {},
  ward_ids: [],
})

export const formOf = (detail: ScenarioDetail): ScenarioForm => ({
  code: detail.code,
  name: detail.name,
  description: detail.description ?? '',
  context_code: detail.context_code,
  trip_count: String(detail.trip_count),
  is_active: detail.is_active,
  counts: Object.fromEntries(
    detail.vehicle_counts.map((item) => [item.vehicle_type_code, String(item.vehicle_count)]),
  ),
  ward_ids: [...detail.ward_ids],
})

/** Số nguyên không âm, chuỗi rỗng coi như không nhập. */
const wholeNumber = (value: string): number | null => {
  const text = value.trim()
  if (text === '') return null
  const parsed = Number(text)
  return Number.isInteger(parsed) && parsed >= 0 ? parsed : null
}

/** Một câu lỗi để hiện trên đầu form, `null` nghĩa là gửi được. */
export function validateForm(form: ScenarioForm): string | null {
  if (!CODE_PATTERN.test(form.code.trim()))
    return 'Mã chỉ gồm chữ thường, số và gạch dưới, bắt đầu bằng chữ cái.'
  if (form.code.trim().length > 50) return 'Mã dài quá 50 ký tự.'
  if (!form.name.trim()) return 'Nhập tên kịch bản.'
  if (form.name.trim().length > 200) return 'Tên dài quá 200 ký tự.'
  if (!form.context_code) return 'Chọn bối cảnh của kịch bản.'
  if (form.description.trim().length > 1000) return 'Mô tả dài quá 1000 ký tự.'

  const trips = wholeNumber(form.trip_count)
  if (trips === null || trips > MAX_TRIP_COUNT)
    return `Số cuốc là số nguyên từ 0 đến ${MAX_TRIP_COUNT}.`

  for (const [code, value] of Object.entries(form.counts)) {
    if (value.trim() === '') continue
    const count = wholeNumber(value)
    if (count === null || count > MAX_TRIP_COUNT) return `Số xe của ${code} không hợp lệ.`
  }
  return null
}

/** Chỉ gọi khi `validateForm` trả `null`. */
export function bodyOf(form: ScenarioForm): CreateScenarioBody {
  return {
    code: form.code.trim(),
    name: form.name.trim(),
    description: form.description.trim() || null,
    context_code: form.context_code,
    trip_count: wholeNumber(form.trip_count) ?? 0,
    is_active: form.is_active,
    // Loại xe để trống hoặc bằng 0 thì không gửi: database chỉ lưu loại thật sự có xe.
    vehicle_counts: Object.entries(form.counts)
      .map(([code, value]) => ({ vehicle_type_code: code, vehicle_count: wholeNumber(value) ?? 0 }))
      .filter((item) => item.vehicle_count > 0),
    ward_ids: [...form.ward_ids],
  }
}
