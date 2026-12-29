/** Số dòng mỗi trang cho ô chọn cạnh thanh phân trang. Dùng chung cho mọi bảng. */
export const PAGE_SIZES = [10, 20, 50, 100] as const

export const DEFAULT_PAGE_SIZE = 20

/**
 * Đọc `page_size` trên URL. Chỉ nhận số có trong `PAGE_SIZES`: người dùng sửa tay thành số lớn
 * thì backend phải trả cả nghìn dòng, còn số lạ thì ô chọn hiện một giá trị không có trong danh sách.
 */
export function readPageSize(value: string | null): number {
  const size = Number(value)
  return (PAGE_SIZES as readonly number[]).includes(size) ? size : DEFAULT_PAGE_SIZE
}
