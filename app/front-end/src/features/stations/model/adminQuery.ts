import { DEFAULT_PAGE_SIZE, readPageSize } from '@/shared/lib/pageSize'
import type { StationCategory } from './category'
import type { StationKind } from './types'

/** Ba trang quản lý trạm, mỗi trang một nhóm. Khóa cũng là đoạn cuối của đường dẫn. */
export const adminGroups = [
  { key: 'car', category: 'charging_car', kind: 'charging', vehicleType: 'car', title: 'Trạm sạc ô tô' },
  {
    key: 'motorbike',
    category: 'charging_motorbike',
    kind: 'charging',
    vehicleType: 'motorbike',
    title: 'Trạm sạc xe máy',
  },
  { key: 'swap', category: 'swap', kind: 'swap', vehicleType: null, title: 'Trụ đổi pin' },
] as const

export type AdminGroup = (typeof adminGroups)[number]
export type AdminGroupKey = AdminGroup['key']

export const findGroup = (key?: string): AdminGroup | undefined =>
  adminGroups.find((group) => group.key === key)

const MAX_PAGE = 1000

/** Trang, tìm kiếm và sắp xếp để trên URL, để gửi link và bấm quay lại được. */
export type AdminQuery = {
  page: number
  /** Số dòng mỗi trang, người dùng chọn được. */
  page_size: number
  q?: string
  sort_by: 'name' | 'free'
  sort_dir: 'asc' | 'desc'
  /** Trạm đang mở trong hộp thoại chi tiết. */
  station?: string
}

const readPage = (value: string | null) => {
  const page = Number(value)
  return Number.isInteger(page) && page > 1 ? Math.min(page, MAX_PAGE) : 1
}

export function readAdminQuery(params: URLSearchParams): AdminQuery {
  const sortBy = params.get('sort_by')
  return {
    page: readPage(params.get('page')),
    page_size: readPageSize(params.get('page_size')),
    q: params.get('q')?.trim() || undefined,
    sort_by: sortBy === 'free' ? 'free' : 'name',
    sort_dir: params.get('sort_dir') === 'desc' ? 'desc' : 'asc',
    station: params.get('station') || undefined,
  }
}

/** Link giữ nguyên phần còn lại của bộ lọc. Đổi bộ lọc thì về trang đầu. */
export function adminLink(group: AdminGroupKey, query: AdminQuery, change: Partial<AdminQuery>) {
  const next = { ...query, ...change }
  // Đổi bộ lọc hay số dòng mỗi trang thì trang cũ không còn nghĩa nữa.
  if (
    change.q !== undefined ||
    change.sort_by !== undefined ||
    change.sort_dir !== undefined ||
    change.page_size !== undefined
  ) {
    next.page = change.page ?? 1
  }
  const params = new URLSearchParams()
  if (next.page > 1) params.set('page', String(next.page))
  if (next.page_size !== DEFAULT_PAGE_SIZE) params.set('page_size', String(next.page_size))
  if (next.q) params.set('q', next.q)
  if (next.sort_by !== 'name') params.set('sort_by', next.sort_by)
  if (next.sort_dir !== 'asc') params.set('sort_dir', next.sort_dir)
  if (next.station) params.set('station', next.station)
  const search = params.toString()
  return `/stations/${group}${search ? `?${search}` : ''}`
}

/** Tham số gửi cho GET /stations. */
export const adminListQuery = (group: AdminGroup, query: AdminQuery) => ({
  page: query.page,
  page_size: query.page_size,
  search: query.q,
  sort_by: query.sort_by,
  sort_dir: query.sort_dir,
  categories: [group.category] as StationCategory[],
})

export const kindOf = (group: AdminGroup): StationKind => group.kind
