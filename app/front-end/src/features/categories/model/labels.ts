import type { CategoryPage } from './types'

/** Một nhóm danh mục chỉ có vài mục, xin hẳn một trang lớn cho xong. */
export const GROUP_PAGE_SIZE = 100

/** Nhãn theo mã, chỉ lấy mục còn dùng. Mã không có trong bảng thì nơi gọi tự lo nhãn dự phòng. */
export function labelsByCode(page?: CategoryPage): Record<string, string> {
  const labels: Record<string, string> = {}
  for (const item of page?.items ?? []) {
    if (item.is_active) labels[item.code] = item.name
  }
  return labels
}
