// Kiểu tạm cho dữ liệu mẫu: contracts/openapi.yaml chưa có schema. Đổi theo hợp đồng khi có.
export type DemandForecast = {
  /** Số trụ sạc đang chạy, không tính trụ hỏng. */
  capacity: number
  hours: { starts_at: string; units_needed: number }[]
}
/** Một ô lưới trên bản đồ; level từ 1 (thấp) đến 5 (cao). */
export type DemandCell = { id: string; level: 1 | 2 | 3 | 4 | 5; boundary: { lat: number; lng: number }[] }
