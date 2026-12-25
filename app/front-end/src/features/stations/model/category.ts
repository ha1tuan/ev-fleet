/**
 * Nhóm trạm người dùng chọn trên bản đồ. Mã khớp nhóm `station_category` của bảng danh mục ở BE;
 * nhãn để cứng ở đây vì chưa có API đọc danh mục.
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
