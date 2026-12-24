import { mockDemandCells, mockForecast } from '@/mocks/data'
import type { DemandCell, DemandForecast } from '../model/types'

// DỮ LIỆU MẪU: backend chưa có hai endpoint này.
export const getDemandForecast = async (): Promise<DemandForecast> => mockForecast
export const listDemandCells = async (): Promise<DemandCell[]> => mockDemandCells
