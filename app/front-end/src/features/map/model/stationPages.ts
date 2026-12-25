import { categoryParam, listStations, type StationPage } from '@/features/stations'
import type { MapQuery } from './mapQuery'

export const PAGE_SIZE = 20
const MAX_REQUEST = 100

/** Chia `pages` trang 20 trạm thành ít request nhất, mỗi request tối đa 100 dòng. */
export function pageRequests(pages: number) {
  const rows = pages * PAGE_SIZE
  const page_size = Math.min(rows, MAX_REQUEST)
  return Array.from({ length: Math.ceil(rows / page_size) }, (_, i) => ({ page: i + 1, page_size }))
}

/**
 * Chưa chọn vị trí thì xếp trạm còn nhiều chỗ lên trước, chọn rồi thì xếp theo khoảng cách.
 * Không có `search`: bản đồ chỉ theo dõi xe, không tìm trạm theo tên.
 * Luôn ghi rõ `sort_dir`: mặc định của BE là `asc`, thiếu nó thì danh sách toàn trạm hết chỗ.
 */
export const listingQuery = ({ at, categories }: Pick<MapQuery, 'at' | 'categories'>) => ({
  categories: categoryParam(categories),
  ...(at
    ? ({ sort_by: 'distance', sort_dir: 'asc', near_lat: at.lat, near_lng: at.lng } as const)
    : ({ sort_by: 'free', sort_dir: 'desc' } as const)),
})

/** Mọi trạm của danh sách bên trái, từ trang đầu tới trang đang mở. */
export async function listStationPages(
  { at, categories, pages }: Pick<MapQuery, 'at' | 'categories' | 'pages'>,
  signal?: AbortSignal,
): Promise<StationPage> {
  // Bỏ chọn hết nhóm nghĩa là không trạm nào khớp, khỏi gọi API.
  if (categories.length === 0) return { items: [], page: 1, page_size: PAGE_SIZE, total: 0 }
  const base = listingQuery({ at, categories })
  const parts = await Promise.all(pageRequests(pages).map((request) => listStations({ ...base, ...request }, signal)))
  // Số mô phỏng đổi giữa hai request thì một trạm có thể nằm ở cả hai phần.
  const byId = new Map(parts.flatMap((part) => part.items).map((station) => [station.id, station]))
  const rows = pages * PAGE_SIZE
  return { items: [...byId.values()].slice(0, rows), page: 1, page_size: rows, total: parts[0].total }
}
