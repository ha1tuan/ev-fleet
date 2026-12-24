import type { VehicleActivity, VehicleType } from './types'

export const activityLabel: Record<VehicleActivity, string> = {
  on_trip: 'Đang chở khách',
  idle: 'Đang rảnh',
  to_pickup: 'Đang đến điểm đón',
}
export const vehicleTypeLabel: Record<VehicleType, string> = { car: 'Ô tô', bike: 'Xe máy' }
