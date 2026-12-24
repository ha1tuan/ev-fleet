import { mockVehicles } from '@/mocks/data'
import type { Vehicle } from '../model/types'

// DỮ LIỆU MẪU: backend chưa có endpoint này.
export const listVehicles = async (): Promise<Vehicle[]> => mockVehicles
