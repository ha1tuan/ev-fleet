import clsx from 'clsx'
import styles from './Sidebar.module.scss'

type Props = { value?: number; tone?: 'brand' | 'danger'; className?: string }

export function SidebarBadge({ value, tone = 'brand', className }: Props) {
  if (!value) return null
  return (
    <span className={clsx(styles.badge, tone === 'danger' && styles.badgeDanger, className)}>
      {value}
    </span>
  )
}
