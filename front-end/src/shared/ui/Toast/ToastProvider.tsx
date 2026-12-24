import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { ToastContext } from './context'

const VISIBLE_MS = 4000

export function ToastProvider({ children }: { children: ReactNode }) {
  // Mỗi lần gọi tạo một object mới, nên thông báo trùng chữ vẫn tính giờ lại từ đầu.
  const [toast, setToast] = useState<{ text: string } | null>(null)
  const show = useCallback((text: string) => setToast({ text }), [])

  useEffect(() => {
    if (!toast) return
    const timer = setTimeout(() => setToast(null), VISIBLE_MS)
    return () => clearTimeout(timer)
  }, [toast])

  return (
    <ToastContext value={show}>
      {children}
      <div role="status" className="pointer-events-none fixed inset-x-4 bottom-6 z-50 flex justify-center">
        {toast && (
          <p className="rounded-lg bg-ink px-5 py-3 font-medium text-white shadow-float">{toast.text}</p>
        )}
      </div>
    </ToastContext>
  )
}
