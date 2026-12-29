import { useEffect, useRef, type ReactNode } from 'react'
import clsx from 'clsx'
import { Button } from '../Button'
import { Icon } from '../Icon'
import styles from './Modal.module.scss'

/**
 * Bề ngang hộp thoại. Mặc định `xl` vì form trong hệ này đều hai cột; hẹp hơn thì nhãn
 * xuống dòng và ô nhập của hai cột lệch nhau. Hộp thoại chỉ hỏi lại một câu thì dùng `sm`.
 */
export type ModalSize = 'sm' | 'md' | 'lg' | 'xl'

const widthClass: Record<ModalSize, string> = {
  sm: 'w-[min(28rem,calc(100vw-2rem))]',
  md: 'w-[min(36rem,calc(100vw-2rem))]',
  lg: 'w-[min(48rem,calc(100vw-2rem))]',
  xl: 'w-[min(64rem,calc(100vw-2rem))]',
}

type Props = {
  /** Có mở hay không. Đóng thì không vẽ gì, nên form bên trong luôn bắt đầu sạch. */
  open: boolean
  title: string
  onClose: () => void
  children: ReactNode
  /** Nút ở chân, ví dụ Lưu và Hủy. */
  footer?: ReactNode
  size?: ModalSize
}

/**
 * Hộp thoại dùng thẻ <dialog> của trình duyệt: có sẵn lớp phủ, bẫy tiêu điểm và phím Esc.
 * Không dùng thư viện ngoài.
 */
export function Modal({ open, title, onClose, children, footer, size = 'xl' }: Props) {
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
      className={clsx(
        'm-auto rounded-2xl bg-white p-0 text-body shadow-float backdrop:bg-ink/40',
        widthClass[size],
      )}
    >
      <div className="flex items-start justify-between gap-4 border-b border-line px-5 py-4">
        <h2 id="modal-title" className="text-lg font-bold text-ink">
          {title}
        </h2>
        <Button tone="ghost" aria-label="Đóng" onClick={onClose} className="-mt-1 -mr-2 min-h-8 px-2">
          <Icon name="close" />
        </Button>
      </div>
      <div className={clsx('max-h-[70vh] overflow-y-auto px-5 py-4', styles.body)}>{children}</div>
      {footer && <div className="flex justify-end gap-2 border-t border-line px-5 py-3">{footer}</div>}
    </dialog>
  )
}
