import { useEffect, useState } from 'react'
import { getRoute } from '../api/routes'
import type { MapQuery } from './mapQuery'
import { routeErrorMessage } from './routeMessage'
import { routeRequestOf } from './routeRequest'
import type { RouteQuery, RouteResponse } from './routeTypes'

export type RouteState = {
  status: 'idle' | 'loading' | 'error' | 'done'
  route?: RouteResponse
  /** Câu tiếng Việt khi lỗi. */
  message?: string
}

/** Khóa nhận dạng một lần tìm đường, để biết kết quả đang giữ có còn đúng với URL không. */
const keyOf = (request: RouteQuery) => `${request.start}|${request.end}|${request.vehicle}`

/**
 * Tìm đường theo URL: có đủ hai điểm khác nhau là gọi luôn, kể cả khi vừa mở link.
 *
 * Không dùng `loader`: loader lỗi một lần là `errorElement` thay cả trang, mà lỗi tìm đường chỉ
 * được phép làm hỏng mỗi cái bảng này.
 */
export function useRoute(query: MapQuery): RouteState {
  const [answer, setAnswer] = useState<{ key: string; state: RouteState }>()
  const request = routeRequestOf(query)
  // Ba chuỗi chứ không phải cả object: đổi bộ lọc trạm không được gọi lại API.
  const { start, end, vehicle } = request ?? {}

  useEffect(() => {
    if (!start || !end || !vehicle) return
    const controller = new AbortController()
    const key = keyOf({ start, end, vehicle })
    getRoute({ start, end, vehicle }, controller.signal)
      .then((route) => {
        // Request đã hủy thì kết quả cũ không được ghi đè lần sau.
        if (!controller.signal.aborted) setAnswer({ key, state: { status: 'done', route } })
      })
      .catch((error: unknown) => {
        if (!controller.signal.aborted) setAnswer({ key, state: { status: 'error', message: routeErrorMessage(error) } })
      })
    return () => controller.abort()
  }, [start, end, vehicle])

  // Trạng thái tính lúc render: chưa đủ điểm là `idle`, có yêu cầu mà chưa có đáp án là `loading`.
  if (!request) return { status: 'idle' }
  return answer?.key === keyOf(request) ? answer.state : { status: 'loading' }
}
