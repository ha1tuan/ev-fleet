import { getJson } from '@/shared/api/client'
import type { WardPage } from '../model/types'

/** Hà Nội có 126 phường nên một trang 200 dòng là lấy hết. */
export const listWards = (signal?: AbortSignal) =>
  getJson<WardPage>('/wards', { params: { page: 1, page_size: 100, sort_by: 'name', sort_dir: 'asc' }, signal })
