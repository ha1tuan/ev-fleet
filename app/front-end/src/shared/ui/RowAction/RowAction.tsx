import { Tooltip } from 'antd'
import { Button } from '@/shared/ui/Button'
import { Icon, type IconName } from '@/shared/ui/Icon'

type Props = {
  icon: IconName
  /** Tên việc: vừa là nhãn cho trình đọc màn hình, vừa là chữ trong tooltip. */
  label: string
  onClick: () => void
  disabled?: boolean
  /** Việc làm mất dữ liệu thì nút đỏ. */
  danger?: boolean
}

/** Một nút thao tác trong bảng: chỉ icon cho đỡ chật, tên việc nằm ở tooltip và aria-label. */
export function RowAction({ icon, label, onClick, disabled, danger }: Props) {
  return (
    <Tooltip title={label}>
      <Button
        tone="ghost"
        aria-label={label}
        disabled={disabled}
        onClick={onClick}
        // CSS của antd thắng class Tailwind cùng độ ưu tiên nên phải thêm dấu `!`.
        className={danger ? 'text-danger!' : undefined}
      >
        <Icon name={icon} />
      </Button>
    </Tooltip>
  )
}
