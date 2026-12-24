import { useEffect, useState } from 'react'
import type { Proposal } from './types'

/** Giờ hiện tại, chỉ cập nhật khi có đề xuất vừa hết hạn, để không vẽ lại cả trang mỗi giây. */
export function useExpiryClock(proposals: Proposal[]) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const next = Math.min(...proposals.map((p) => Date.parse(p.expires_at)).filter((t) => t > now))
    if (!Number.isFinite(next)) return
    const timer = setTimeout(() => setNow(Date.now()), Math.max(0, next - Date.now()) + 20)
    return () => clearTimeout(timer)
  }, [proposals, now])
  return now
}
