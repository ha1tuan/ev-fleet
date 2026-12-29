import { DEFAULT_PAGE_SIZE, readPageSize } from '@/shared/lib/pageSize'
import type { ScenarioQuery } from './types'

const MAX_PAGE = 1000

const SORT_COLUMNS = ['name', 'trip_count', 'updated_at'] as const
export type ScenarioSortBy = (typeof SORT_COLUMNS)[number]

/** Trang, tìm kiếm, bộ lọc và kịch bản đang mở đều để trên URL, để gửi link được. */
export type ScenarioQueryState = {
  page: number
  /** Số dòng mỗi trang, người dùng chọn được. */
  page_size: number
  q?: string
  sort_by: ScenarioSortBy
  sort_dir: 'asc' | 'desc'
  /** Mã bối cảnh, ví dụ `rain`. */
  context?: string
  /** Bỏ trống là lấy cả kịch bản đang bật lẫn đang tắt. */
  active?: boolean
  /** Kịch bản đang mở trong hộp thoại chi tiết. */
  scenario?: string
}

const readPage = (value: string | null) => {
  const page = Number(value)
  return Number.isInteger(page) && page > 1 ? Math.min(page, MAX_PAGE) : 1
}

const readActive = (value: string | null) => (value === 'true' ? true : value === 'false' ? false : undefined)

export function readScenarioQuery(params: URLSearchParams): ScenarioQueryState {
  const sortBy = params.get('sort_by')
  return {
    page: readPage(params.get('page')),
    page_size: readPageSize(params.get('page_size')),
    q: params.get('q')?.trim() || undefined,
    sort_by: SORT_COLUMNS.find((column) => column === sortBy) ?? 'updated_at',
    sort_dir: params.get('sort_dir') === 'asc' ? 'asc' : 'desc',
    context: params.get('context')?.trim() || undefined,
    active: readActive(params.get('active')),
    scenario: params.get('scenario') || undefined,
  }
}

/** Link giữ nguyên phần còn lại của bộ lọc. Đổi bộ lọc thì về trang đầu. */
export function scenarioLink(query: ScenarioQueryState, change: Partial<ScenarioQueryState>) {
  const next = { ...query, ...change }
  const changedFilter =
    change.q !== undefined ||
    change.sort_by !== undefined ||
    change.sort_dir !== undefined ||
    change.context !== undefined ||
    change.active !== undefined ||
    change.page_size !== undefined
  if (changedFilter) next.page = change.page ?? 1

  const params = new URLSearchParams()
  if (next.page > 1) params.set('page', String(next.page))
  if (next.page_size !== DEFAULT_PAGE_SIZE) params.set('page_size', String(next.page_size))
  if (next.q) params.set('q', next.q)
  // Mặc định không nằm trên URL cho link ngắn và dễ đọc.
  if (next.sort_by !== 'updated_at') params.set('sort_by', next.sort_by)
  if (next.sort_dir !== 'desc') params.set('sort_dir', next.sort_dir)
  if (next.context) params.set('context', next.context)
  if (next.active !== undefined) params.set('active', String(next.active))
  if (next.scenario) params.set('scenario', next.scenario)
  const search = params.toString()
  return `/scenarios${search ? `?${search}` : ''}`
}

/** Tham số gửi cho GET /scenarios. */
export const scenarioListQuery = (query: ScenarioQueryState): ScenarioQuery => ({
  page: query.page,
  page_size: query.page_size,
  search: query.q,
  sort_by: query.sort_by,
  sort_dir: query.sort_dir,
  context_code: query.context,
  is_active: query.active,
})
