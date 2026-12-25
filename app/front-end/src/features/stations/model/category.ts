/**
 * Nhóm trạm người dùng chọn trên bản đồ. Mã là một phần của hợp đồng API nên để ở đây, vì bộ lọc
 * phải chạy được ngay cả khi chưa tải xong danh mục. Nhãn thật lấy từ `GET /categories`
 * (nhóm `station_category`); nhãn dưới đây chỉ là dự phòng khi API chưa trả lời hoặc lỗi.
 */
export const stationCategories = [
  { key: 'swap', label: 'Điểm đổi pin' },
  { key: 'charging_motorbike', label: 'Trạm sạc xe máy' },
  { key: 'charging_car', label: 'Trạm sạc ô tô' },
] as const

export type StationCategory = (typeof stationCategories)[number]['key']

export const ALL_CATEGORIES: StationCategory[] = stationCategories.map((c) => c.key)

/** Lọc cả ba nhóm thì không gửi tham số, để BE chạy nhánh không lọc. */
export const categoryParam = (categories: StationCategory[]) =>
  categories.length === ALL_CATEGORIES.length ? undefined : categories
