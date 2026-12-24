import { useRevalidator, useRouteError } from 'react-router'
import { Button } from '@/shared/ui/Button'

export function RouteError() {
  const error = useRouteError()
  const { revalidate, state } = useRevalidator()
  if (import.meta.env.DEV) console.error(error)
  return (
    <div role="alert" className="grid justify-items-start gap-3 p-8">
      <h1 className="text-2xl font-bold">Không tải được trang này</h1>
      <p>Kiểm tra kết nối mạng rồi thử lại. Nếu vẫn lỗi, báo cho bộ phận kỹ thuật.</p>
      <Button tone="primary" disabled={state === 'loading'} onClick={() => void revalidate()}>
        Thử lại
      </Button>
    </div>
  )
}
