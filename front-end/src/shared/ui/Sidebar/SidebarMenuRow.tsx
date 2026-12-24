import clsx from 'clsx'
import { useId } from 'react'
import { Icon } from '@/shared/ui/Icon'
import { SidebarBadge } from './SidebarBadge'
import { SidebarLinkRow } from './SidebarLinkRow'
import type { SidebarMenu } from './types'
import styles from './Sidebar.module.scss'

type Props = {
  item: SidebarMenu
  open: boolean
  collapsed: boolean
  selectedKey: string
  onToggle: (key: string) => void
  onSelect?: (key: string) => void
}

export function SidebarMenuRow({ item, open, collapsed, selectedKey, onToggle, onSelect }: Props) {
  const id = useId()
  const active = item.children.some((child) => child.key === selectedKey)
  return (
    <li className={styles.row}>
      <button
        type="button"
        className={clsx(styles.item, active && styles.itemActive)}
        aria-label={collapsed ? item.label : undefined}
        aria-expanded={collapsed ? undefined : open}
        aria-controls={id}
        onClick={() => !collapsed && onToggle(item.key)}
      >
        <Icon name={item.icon} />
        {!collapsed && <span className={styles.label}>{item.label}</span>}
        <SidebarBadge value={item.badge} tone={item.badgeTone} />
        {!collapsed && <Icon name="chevronDown" className={styles.chevron} />}
      </button>
      <div id={id} className={styles.sub} hidden={!open && !collapsed}>
        {collapsed && <p className={styles.subTitle}>{item.label}</p>}
        <ul>
          {item.children.map((child) => (
            <SidebarLinkRow key={child.key} item={child} selected={child.key === selectedKey} onSelect={onSelect} />
          ))}
        </ul>
      </div>
    </li>
  )
}
