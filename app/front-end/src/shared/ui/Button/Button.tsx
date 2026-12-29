import type { ComponentProps } from 'react'
import { Button as AntButton } from 'antd'

/**
 * Giọng của nút, giữ nguyên tên cũ để chỗ gọi không phải sửa:
 * - `primary` việc chính của màn hình, `secondary` việc phụ có viền,
 * - `danger` việc mất dữ liệu, `ghost` nút trong bảng, chỉ có chữ.
 */
export type ButtonTone = 'primary' | 'secondary' | 'danger' | 'ghost'

type Props = Omit<ComponentProps<typeof AntButton>, 'type' | 'danger' | 'style'> & {
  tone?: ButtonTone
  /** Kiểu của thẻ <button>; `submit` để gửi form. */
  type?: 'button' | 'submit'
}

const variant = {
  primary: { type: 'primary' },
  secondary: { type: 'default' },
  danger: { type: 'primary', danger: true },
  ghost: { type: 'link' },
} as const

export function Button({ tone = 'secondary', type = 'button', ...rest }: Props) {
  return <AntButton {...variant[tone]} htmlType={type} {...rest} />
}
