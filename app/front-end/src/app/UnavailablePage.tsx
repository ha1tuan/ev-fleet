import { Link, useLocation } from 'react-router'
import { buttonClass } from '@/shared/ui/Button'
import { navKeyOf, plannedScreens } from './navItems'

/** Dùng cho màn hình có trong menu nhưng chưa làm, và cho đường dẫn không tồn tại. */
export function UnavailablePage() {
  const planned = plannedScreens.includes(navKeyOf(useLocation().pathname))
  return (
    <div className="grid justify-items-start gap-3 p-8">
      <h1 className="text-2xl font-bold">{planned ? 'Màn hình này chưa làm' : 'Không tìm thấy trang'}</h1>
      <p>{planned ? 'Hiện mới có Tổng quan và Bản đồ.' : 'Đường dẫn có thể đã đổi hoặc bị gõ sai.'}</p>
      <Link to="/" className={buttonClass()}>
        Về Tổng quan
      </Link>
    </div>
  )
}
