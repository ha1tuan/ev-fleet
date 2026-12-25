import type { AdminGroup } from './adminQuery'
import type { CreateStationBody, StationDetail, StationStatus, UpdateStationBody } from './types'

/** Giá trị trên form, tất cả là chuỗi vì input trả chuỗi. */
export type StationForm = {
  name: string
  status: StationStatus
  address: string
  operator: string
  opening_hours: string
  lat: string
  lng: string
  power_kw: string
  port_count: string
  slot_count: string
  battery_type: string
}

/** Giữa Hà Nội, để trạm mới không rơi ra ngoài bản đồ. */
export const emptyForm = (): StationForm => ({
  name: '',
  status: 'operational',
  address: '',
  operator: '',
  opening_hours: '24/7',
  lat: '21.0278',
  lng: '105.8342',
  power_kw: '60',
  port_count: '4',
  slot_count: '12',
  battery_type: '',
})

export const formOf = (station: StationDetail): StationForm => ({
  ...emptyForm(),
  name: station.name ?? '',
  status: station.status,
  address: station.address ?? '',
  operator: station.operator ?? '',
  opening_hours: station.opening_hours ?? '',
  lat: String(station.lat),
  lng: String(station.lng),
})

const trimmed = (value: string) => value.trim() || null

const coord = (value: string, limit: number) => {
  const parsed = Number(value.trim())
  return value.trim() !== '' && Number.isFinite(parsed) && Math.abs(parsed) <= limit ? parsed : null
}

const count = (value: string) => {
  const parsed = Number(value.trim())
  return Number.isInteger(parsed) && parsed >= 1 && parsed <= 100 ? parsed : null
}

const power = (value: string) => {
  const parsed = Number(value.trim())
  return Number.isFinite(parsed) && parsed > 0 && parsed <= 1000 ? parsed : null
}

/** Lỗi theo từng trường, rỗng nghĩa là gửi được. */
export type FormErrors = Partial<Record<keyof StationForm, string>>

export function validate(form: StationForm, group: AdminGroup, creating: boolean): FormErrors {
  const errors: FormErrors = {}
  if (!form.name.trim()) errors.name = 'Nhập tên trạm'
  else if (form.name.trim().length > 100) errors.name = 'Tên dài quá 100 ký tự'
  if (coord(form.lat, 90) === null) errors.lat = 'Vĩ độ từ -90 đến 90'
  if (coord(form.lng, 180) === null) errors.lng = 'Kinh độ từ -180 đến 180'
  if (!creating) return errors
  if (group.kind === 'charging') {
    if (power(form.power_kw) === null) errors.power_kw = 'Công suất từ 1 đến 1000 kW'
    if (count(form.port_count) === null) errors.port_count = 'Số cổng từ 1 đến 100'
  } else {
    if (count(form.slot_count) === null) errors.slot_count = 'Số ngăn từ 1 đến 100'
    if (!form.battery_type.trim()) errors.battery_type = 'Nhập loại pin'
  }
  return errors
}

/** Chỉ gọi khi `validate` không còn lỗi. */
export function toCreateBody(form: StationForm, group: AdminGroup): CreateStationBody {
  const charging = group.kind === 'charging'
  return {
    ...toUpdateBody(form),
    kind: group.kind,
    vehicle_type: charging ? group.vehicleType : null,
    power_kw: charging ? power(form.power_kw) : null,
    port_count: charging ? count(form.port_count) : null,
    slot_count: charging ? null : count(form.slot_count),
    battery_type: charging ? null : trimmed(form.battery_type),
  }
}

export function toUpdateBody(form: StationForm): UpdateStationBody {
  return {
    name: form.name.trim(),
    status: form.status,
    address: trimmed(form.address),
    operator: trimmed(form.operator),
    opening_hours: trimmed(form.opening_hours),
    lat: coord(form.lat, 90) ?? 0,
    lng: coord(form.lng, 180) ?? 0,
  }
}
