import { useEffect, useState } from 'react'

/** Giờ hiện tại, cập nhật mỗi giây. Chỉ dùng ở component nhỏ như đồng hồ đếm ngược. */
export function useNow() {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [])
  return now
}
