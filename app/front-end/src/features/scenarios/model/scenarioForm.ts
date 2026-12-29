import type { CreateScenarioBody, ScenarioDetail } from './types'

const CODE_PATTERN = /^[a-z][a-z0-9_]*$/
const MAX_CODE = 50
const MAX_TRIP_COUNT = 10_000_000

/** Bỏ dấu tiếng Việt, `đ` thành `d`. */
const plain = (text: string) =>
  text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/gi, 'd')
    .toLowerCase()

/**
 * Mã tự sinh từ tên kịch bản: người dùng không phải nghĩ mã, nhưng vẫn sửa được.
 * Trả chuỗi rỗng khi tên chưa đủ để đoán, để form không điền bừa một mã vô nghĩa.
 */
export function codeOf(name: string): string {
  const base = plain(name)
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
  if (!base) return ''
  // Backend bắt mã mở đầu bằng chữ cái, nên tên kiểu "30 Tết" cần tiền tố.
  const code = /^[0-9]/.test(base) ? `kb_${base}` : base
  if (code.length <= MAX_CODE) return code
  const cut = code.slice(0, MAX_CODE)
  // Cắt giữa một từ thì bỏ hẳn từ dở đó, mã cụt nửa chừng khó đọc hơn là ngắn.
  const whole = code[MAX_CODE] === '_' ? cut : cut.slice(0, cut.lastIndexOf('_'))
  return (whole || cut).replace(/_+$/, '')
}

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
  if (form.code.trim().length > MAX_CODE) return `Mã dài quá ${MAX_CODE} ký tự.`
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

/** Giá trị thô của `Form` antd: ô số để trống trả `null`, ô chưa dựng trả `undefined`. */
export type ScenarioFormValues = Partial<{
  [K in Exclude<keyof ScenarioForm, 'counts'>]: ScenarioForm[K] | null
}> & { counts?: Record<string, string | null | undefined> | null }

/**
 * Gộp giá trị antd trả về với giá trị ban đầu, rồi dọn `null` để `bodyOf` dùng được.
 * `undefined` là trường không có trên form (giữ giá trị cũ), còn `null` là người dùng đã xóa
 * trắng ô đó — hai cái khác nhau, nhập nhèm là tự điền lại số cũ sau lưng người dùng.
 */
export function formValuesOf(initial: ScenarioForm, values: ScenarioFormValues): ScenarioForm {
  const text = <K extends keyof ScenarioForm>(key: K, fallback: string) =>
    values[key as keyof ScenarioFormValues] === undefined
      ? fallback
      : ((values[key as keyof ScenarioFormValues] as string | null) ?? '')
  const counts = { ...initial.counts, ...(values.counts ?? {}) }

  return {
    code: text('code', initial.code),
    name: text('name', initial.name),
    description: text('description', initial.description),
    context_code: text('context_code', initial.context_code),
    trip_count: text('trip_count', initial.trip_count),
    is_active: values.is_active ?? initial.is_active,
    counts: Object.fromEntries(
      Object.entries(counts).map(([code, value]) => [code, value ?? '']),
    ),
    ward_ids: values.ward_ids ?? initial.ward_ids,
  }
}
