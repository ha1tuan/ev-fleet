import clsx from 'clsx'
// no-inline: <use> không đọc được sprite khi nó bị nhúng thành data URI.
import sprite from './icons.svg?no-inline'
import type { IconName } from './names'

type Props = { name: IconName; className?: string }

/** Icon trang trí, lấy màu chữ của phần tử cha. Nút chỉ có icon phải tự đặt aria-label. */
export function Icon({ name, className }: Props) {
  return (
    <svg className={clsx('shrink-0', className ?? 'size-5')} aria-hidden="true">
      <use href={`${sprite}#${name}`} />
    </svg>
  )
}
