import { Link } from 'react-router'
import { Icon } from '@/shared/ui/Icon'
import { SidebarBadge } from './SidebarBadge'
import type { SidebarLink } from './types'
import styles from './Sidebar.module.scss'

type Props = { item: SidebarLink; selected: boolean; onSelect?: (key: string) => void }

export function SidebarLinkRow({ item, selected, onSelect }: Props) {
  const content = (
    <>
      {item.icon && <Icon name={item.icon} />}
      <span className={styles.label}>{item.label}</span>
      <SidebarBadge value={item.badge} tone={item.badgeTone} />
    </>
  )
  return (
    <li className={styles.row}>
      {item.disabled ? (
        <span className={styles.item} aria-disabled="true">
          {content}
        </span>
      ) : (
        <Link
          to={item.to}
          className={styles.item}
          aria-current={selected ? 'page' : undefined}
          onClick={() => onSelect?.(item.key)}
        >
          {content}
        </Link>
      )}
    </li>
  )
}
