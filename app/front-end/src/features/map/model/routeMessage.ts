import { ApiError } from '@/shared/api/errors'

/** Rẽ nhánh theo `code` của backend, không theo `message`. */
const messages: Record<string, string> = {
  ROUTE_POINT_OUT_OF_BOUNDS:
    'Điểm nằm ngoài vùng bản đồ Hà Nội. Kiểm tra lại thứ tự: vĩ độ trước, kinh độ sau.',
  ROUTE_POINT_NOT_SNAPPED: 'Quanh điểm này không có đường xe đi được. Thử dời điểm ra gần đường hơn.',
  ROUTE_NOT_FOUND: 'Không có đường nối hai điểm này.',
  ROUTE_ENGINE_UNAVAILABLE: 'Dịch vụ tìm đường đang không phản hồi. Thử lại sau.',
  INVALID_REQUEST: 'Tọa độ không hợp lệ. Nhập dạng vĩ độ,kinh độ, ví dụ 21.0285,105.8542.',
  NETWORK: 'Không kết nối được tới máy chủ.',
  BAD_RESPONSE: 'Không kết nối được tới máy chủ.',
}

/** Đổi lỗi thành một câu tiếng Việt. Mã lạ thì câu chung kèm `request_id` để tra log. */
export function routeErrorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) return 'Không tìm được đường, thử lại sau.'
  const known = messages[error.code]
  if (known) return known
  const id = error.requestId ? ` (mã lỗi ${error.requestId})` : ''
  return `Không tìm được đường, thử lại sau${id}.`
}
