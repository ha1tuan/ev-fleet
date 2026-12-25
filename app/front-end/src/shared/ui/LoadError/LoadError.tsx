import type { ApiError } from '../../api/errors'
import { formatClock } from '../../lib/format'
import { Button } from '../Button'

type Props = {
  error: ApiError
  retry: () => void
  loading: boolean
  /** Mốc giờ của số cũ vẫn đang hiện, không có thì là chưa tải được lần nào. */
  staleAt?: string
  className?: string
}

/** Báo lỗi trong một khung, phần còn lại của trang vẫn dùng được. */
export function LoadError({ error, retry, loading, staleAt, className }: Props) {
  return (
    <div role="alert" className={className}>
      <div className="grid justify-items-start gap-2 rounded-lg bg-danger-soft p-3">
        <p className="font-semibold text-danger">
          {staleAt ? `Chưa cập nhật được, đang hiện số lúc ${formatClock(staleAt)}` : 'Không tải được dữ liệu trạm'}
        </p>
        <p className="text-xs/4.5">
          Kiểm tra máy chủ API đang chạy rồi thử lại.
          {error.requestId && ` Mã tra cứu: ${error.requestId}`}
        </p>
        <Button disabled={loading} onClick={retry}>
          Thử lại
        </Button>
      </div>
    </div>
  )
}
