import clsx from 'clsx'
import { useState, type KeyboardEvent } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/shared/ui/Icon'
import { findParentKey } from './findParentKey'
import { SidebarAccount } from './SidebarAccount'
import { SidebarLinkRow } from './SidebarLinkRow'
import { SidebarMenuRow } from './SidebarMenuRow'
import type { SidebarAccountInfo, SidebarItem } from './types'
import styles from './Sidebar.module.scss'

type Props = {
  /** Bấm vào logo thì mở trang `to`. Khi thu gọn, logo là nút mở rộng. */
  brand: { key: string; to: string; title: string; logoFull: string; logoCompact: string }
  /** Không truyền thì ẩn phần tài khoản ở chân thanh bên. */
  account?: SidebarAccountInfo
  items: SidebarItem[]
  selectedKey: string
  defaultOpenKeys?: string[]
  collapsed?: boolean
  /** Không truyền thì ẩn nút thu gọn. */
  onCollapse?: (collapsed: boolean) => void
  onSelect?: (key: string) => void
  className?: string
}

const withParent = (keys: string[], items: SidebarItem[], selectedKey: string) => {
  const parent = findParentKey(items, selectedKey)
  return parent && !keys.includes(parent) ? [...keys, parent] : keys
}

// Mũi tên lên, xuống chuyển giữa các mục đang hiện.
function moveFocus(event: KeyboardEvent<HTMLElement>) {
  if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return
  const rows = [...event.currentTarget.querySelectorAll<HTMLElement>('a, button')].filter((el) =>
    el.checkVisibility({ visibilityProperty: true }),
  )
  const index = rows.findIndex((el) => el === document.activeElement)
  if (index < 0) return
  event.preventDefault()
  rows[(index + (event.key === 'ArrowDown' ? 1 : -1) + rows.length) % rows.length].focus()
}

/** Thanh bên dùng chung: thêm màn hình mới chỉ cần thêm một object vào `items`. */
export function Sidebar({
  brand,
  account,
  items,
  selectedKey,
  defaultOpenKeys = [],
  collapsed = false,
  onCollapse,
  onSelect,
  className,
}: Props) {
  const [openKeys, setOpenKeys] = useState(() => withParent(defaultOpenKeys, items, selectedKey))
  const [lastSelected, setLastSelected] = useState(selectedKey)
  if (lastSelected !== selectedKey) {
    setLastSelected(selectedKey)
    setOpenKeys(withParent(openKeys, items, selectedKey))
  }

  const toggle = (key: string) =>
    setOpenKeys((keys) => (keys.includes(key) ? keys.filter((k) => k !== key) : [...keys, key]))

  const renderItem = (item: SidebarItem, index: number) => {
    if ('type' in item) {
      if (item.type === 'divider') return <li key={`divider-${index}`} role="separator" className={styles.divider} />
      return (
        <li key={`group-${item.label}`} className={styles.group}>
          {!collapsed && <p className={styles.groupLabel}>{item.label}</p>}
          <ul aria-label={item.label}>{item.children.map(renderItem)}</ul>
        </li>
      )
    }
    if ('children' in item)
      return (
        <SidebarMenuRow
          key={item.key}
          item={item}
          open={openKeys.includes(item.key)}
          collapsed={collapsed}
          selectedKey={selectedKey}
          onToggle={toggle}
          onSelect={onSelect}
        />
      )
    return <SidebarLinkRow key={item.key} item={item} selected={item.key === selectedKey} onSelect={onSelect} />
  }

  const canExpand = collapsed && onCollapse !== undefined

  return (
    <aside className={clsx(styles.sidebar, collapsed && styles.collapsed, className)}>
      <div className={styles.brand}>
        {!canExpand && (
          <Link to={brand.to} className={styles.home} onClick={() => onSelect?.(brand.key)}>
            {collapsed ? (
              <img src={brand.logoCompact} alt={brand.title} className={styles.logoCompact} />
            ) : (
              <img src={brand.logoFull} alt={brand.title} className={styles.logoFull} />
            )}
          </Link>
        )}
        {/* Một nút cho cả hai trạng thái, để bấm bằng bàn phím xong không mất focus. */}
        {onCollapse && (
          <button
            type="button"
            className={collapsed ? styles.expand : styles.toggle}
            aria-label={collapsed ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên'}
            onClick={() => onCollapse(!collapsed)}
          >
            {collapsed ? (
              <>
                <img src={brand.logoCompact} alt="" className={styles.logoCompact} />
                <Icon name="expand" className={clsx('size-5', styles.expandIcon)} />
                <span className={styles.label}>Mở rộng thanh bên</span>
              </>
            ) : (
              <Icon name="collapse" />
            )}
          </button>
        )}
      </div>
      <nav className={styles.nav} aria-label="Điều hướng chính" onKeyDown={moveFocus}>
        <ul>{items.map(renderItem)}</ul>
      </nav>
      {account && <SidebarAccount account={account} collapsed={collapsed} />}
    </aside>
  )
}
