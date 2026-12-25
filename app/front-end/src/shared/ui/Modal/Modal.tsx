import { useEffect, useRef, type ReactNode } from 'react'
import { Button } from '../Button'
import { Icon } from '../Icon'

type Props = {
  /** Có mở hay không. Đóng thì không vẽ gì, nên form bên trong luôn bắt đầu sạch. */
  open: boolean
  title: string
  onClose: () => void
  children: ReactNode
  /** Nút ở chân, ví dụ Lưu và Hủy. */
  footer?: ReactNode
}

/**
 * Hộp thoại dùng thẻ <dialog> của trình duyệt: có sẵn lớp phủ, bẫy tiêu điểm và phím Esc.
 * Không dùng thư viện ngoài.
 */
export function Modal({ open, title, onClose, children, footer }: Props) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = ref.current
    if (!dialog) return
    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()
  }, [open])

  if (!open) return null
  return (
    <dialog
      ref={ref}
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      aria-labelledby="modal-title"
      className="m-auto w-[min(36rem,calc(100vw-2rem))] rounded-2xl bg-white p-0 text-body shadow-float backdrop:bg-ink/40"
    >
      <div className="flex items-start justify-between gap-4 border-b border-line px-5 py-4">
        <h2 id="modal-title" className="text-lg font-bold text-ink">
          {title}
        </h2>
        <Button tone="ghost" aria-label="Đóng" onClick={onClose} className="-mt-1 -mr-2 min-h-8 px-2">
          <Icon name="close" />
        </Button>
      </div>
      <div className="max-h-[70vh] overflow-y-auto px-5 py-4">{children}</div>
      {footer && <div className="flex justify-end gap-2 border-t border-line px-5 py-3">{footer}</div>}
    </dialog>
  )
}
