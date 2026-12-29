import type { CreateScenarioEventBody, ScenarioEventDetail } from './types'

/** Sự kiện nhắm vào một trạm, hoặc nhân một hệ số lên một vùng. Giống `domain/scenario/event.py`. */
const NEEDS_STATION = ['station_down']
const NEEDS_MAGNITUDE = ['demand_surge', 'traffic_jam']

const MAX_MAGNITUDE = 1000

export type ScenarioEventForm = {
  scenario_id: string
  event_type_code: string
  name: string
  /** Giờ trong ngày dạng `HH:MM`, giờ Hà Nội. */
  starts_at: string
  ends_at: string
  station_id: string
  magnitude: string
  /** Mảng rỗng nghĩa là theo vùng của kịch bản. */
  ward_ids: string[]
  is_active: boolean
}

/**
 * Trường nào hiện cho loại sự kiện nào. Mã lạ thì hiện hết: danh mục nằm ở database nên
 * backend thêm loại mới lúc nào cũng được, không được khóa người dùng vì web chưa biết mã đó.
 */
export function fieldsFor(eventTypeCode: string) {
  const known = NEEDS_STATION.includes(eventTypeCode) || NEEDS_MAGNITUDE.includes(eventTypeCode)
  if (!known) return { station: true, magnitude: true, wards: true }
  const station = NEEDS_STATION.includes(eventTypeCode)
  return { station, magnitude: !station, wards: !station }
}

export const emptyEventForm = (scenarioId: string): ScenarioEventForm => ({
  scenario_id: scenarioId,
  event_type_code: 'demand_surge',
  name: '',
  starts_at: '07:00',
  ends_at: '09:00',
  station_id: '',
  magnitude: '2',
  ward_ids: [],
  is_active: true,
})

/** API trả `HH:MM:SS`, ô giờ của trình duyệt dùng `HH:MM`. */
const clock = (time: string) => time.slice(0, 5)

export const eventFormOf = (detail: ScenarioEventDetail): ScenarioEventForm => ({
  scenario_id: detail.scenario_id,
  event_type_code: detail.event_type_code,
  name: detail.name ?? '',
  starts_at: clock(detail.starts_at),
  ends_at: clock(detail.ends_at),
  station_id: detail.station_id ?? '',
  magnitude: detail.magnitude === null ? '' : String(detail.magnitude),
  ward_ids: [...detail.ward_ids],
  is_active: detail.is_active,
})

const magnitudeOf = (value: string): number | null => {
  const parsed = Number(value.trim())
  return value.trim() !== '' && Number.isFinite(parsed) && parsed > 0 && parsed <= MAX_MAGNITUDE
    ? parsed
    : null
}

/** Một câu lỗi để hiện trên đầu form, `null` nghĩa là gửi được. */
export function validateEventForm(form: ScenarioEventForm): string | null {
  if (!form.event_type_code) return 'Chọn loại sự kiện.'
  if (form.name.trim().length > 200) return 'Tên dài quá 200 ký tự.'
  if (!/^\d{2}:\d{2}$/.test(form.starts_at) || !/^\d{2}:\d{2}$/.test(form.ends_at))
    return 'Nhập giờ bắt đầu và giờ kết thúc.'
  if (form.starts_at >= form.ends_at)
    return 'Giờ kết thúc phải sau giờ bắt đầu. Khung giờ qua nửa đêm thì tách thành hai sự kiện.'

  const fields = fieldsFor(form.event_type_code)
  if (fields.station && !fields.magnitude && !form.station_id) return 'Chọn trạm bị ảnh hưởng.'
  if (fields.magnitude && !fields.station && magnitudeOf(form.magnitude) === null)
    return `Hệ số nhân là số lớn hơn 0 và không quá ${MAX_MAGNITUDE}.`
  return null
}

/** Chỉ gọi khi `validateEventForm` trả `null`. */
export function eventBodyOf(form: ScenarioEventForm): CreateScenarioEventBody {
  // Đổi loại rồi lưu thì trường của loại cũ không được gửi theo, nếu không backend trả
  // 400 SCENARIO_EVENT_TARGET_INVALID.
  const fields = fieldsFor(form.event_type_code)
  return {
    scenario_id: form.scenario_id,
    event_type_code: form.event_type_code,
    name: form.name.trim() || null,
    starts_at: form.starts_at,
    ends_at: form.ends_at,
    station_id: fields.station ? form.station_id || null : null,
    magnitude: fields.magnitude ? magnitudeOf(form.magnitude) : null,
    params: {},
    ward_ids: fields.wards ? [...form.ward_ids] : [],
    is_active: form.is_active,
  }
}

/** Giá trị thô của `Form` antd: ô số để trống trả `null`, ô chưa dựng trả `undefined`. */
export type ScenarioEventFormValues = Partial<{
  [K in keyof ScenarioEventForm]: ScenarioEventForm[K] | null
}>

/**
 * Gộp giá trị antd trả về với giá trị ban đầu rồi dọn `null`. `undefined` là trường không có
 * trên form (loại sự kiện này không cần), còn `null` là người dùng đã xóa trắng ô đó.
 */
export function eventValuesOf(
  initial: ScenarioEventForm,
  values: ScenarioEventFormValues,
): ScenarioEventForm {
  const text = (key: keyof ScenarioEventForm, fallback: string) =>
    values[key] === undefined ? fallback : ((values[key] as string | null) ?? '')

  return {
    scenario_id: initial.scenario_id,
    event_type_code: text('event_type_code', initial.event_type_code),
    name: text('name', initial.name),
    starts_at: text('starts_at', initial.starts_at),
    ends_at: text('ends_at', initial.ends_at),
    station_id: text('station_id', initial.station_id),
    magnitude: text('magnitude', initial.magnitude),
    ward_ids: values.ward_ids ?? initial.ward_ids,
    is_active: values.is_active ?? initial.is_active,
  }
}
