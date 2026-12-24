import { mockStations } from '@/mocks/data'
import type { Station } from '../model/types'

// DỮ LIỆU MẪU: backend chưa có endpoint này.
export const listStations = async (): Promise<Station[]> => mockStations
