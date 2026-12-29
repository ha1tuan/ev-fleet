import type { ReactNode } from 'react'
import { Modal as AntModal } from 'antd'
import styles from './Modal.module.scss'
import { MODAL_WIDTH, type ModalSize } from './size'

type Props = {
  /** Đóng thì không dựng cây con, nên form bên trong luôn bắt đầu sạch. */
  open: boolean
  title: string
  onClose: () => void
  children: ReactNode
  /** Nút ở chân, ví dụ Lưu và Hủy. */
  footer?: ReactNode
  size?: ModalSize
}

/** Hộp thoại của antd, đã chốt sẵn cỡ và cách đóng cho cả hệ. */
export function Modal({ open, title, onClose, children, footer, size = 'xl' }: Props) {
  if (!open) return null
  return (
    <AntModal
      open
      title={title}
      width={MODAL_WIDTH[size]}
      onCancel={onClose}
      // Bấm ra ngoài không đóng: form dài, lỡ tay là mất hết những gì vừa nhập.
      mask={{ closable: false }}
      destroyOnHidden
      footer={footer ?? null}
      classNames={{ body: styles.body }}
    >
      {children}
    </AntModal>
  )
}
