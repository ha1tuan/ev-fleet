import clsx from 'clsx'
import { useState, type ReactNode } from 'react'
import { Menu, type MenuProps } from 'antd'
import { Link } from 'react-router'
import { Icon, type IconName } from '@/shared/ui/Icon'
import { findParentKey } from './findParentKey'
import { SidebarAccount } from './SidebarAccount'
import { SidebarBadge } from './SidebarBadge'
import type { SidebarAccountInfo, SidebarItem, SidebarLink } from './types'
import styles from './Sidebar.module.scss'

type MenuItem = Required<MenuProps>['items'][number]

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

/**
 * Icon của một mục. Khi thu gọn chỉ còn icon, nên icon phải mang tên mục cho trình đọc màn hình
 * và đeo luôn số đếm, vì chữ đã bị giấu.
 */
function itemIcon(
  name: IconName,
  label: string,
  collapsed: boolean,
  badge?: number,
  badgeTone?: 'brand' | 'danger',
): ReactNode {
  // antd đặt cỡ icon của menu bằng CSS-in-JS nên phải ghi đè bằng dấu `!` của Tailwind.
  if (!collapsed) return <Icon name={name} className="size-5!" />
  return (
    <span role="img" aria-label={label} className="relative inline-grid place-items-center">
      <Icon name={name} className="size-5!" />
      <SidebarBadge value={badge} tone={badgeTone} className="absolute -top-2 -right-3" />
    </span>
  )
}

function linkLabel(item: SidebarLink, selected: boolean, onSelect?: (key: string) => void) {
  const inner = (
    <>
      <span className="min-w-0 flex-1 truncate">{item.label}</span>
      <SidebarBadge value={item.badge} tone={item.badgeTone} />
    </>
  )
  // Mục khóa không phải link: không có đích để đi thì không cho bấm.
  if (item.disabled)
    return (
      <span aria-disabled="true" className={styles.rowLabel}>
        {inner}
      </span>
    )
  return (
    <Link
      to={item.to}
      aria-current={selected ? 'page' : undefined}
      onClick={() => onSelect?.(item.key)}
      className={styles.rowLabel}
    >
      {inner}
    </Link>
  )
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

  const toMenuItem = (item: SidebarItem | SidebarLink, index: number): MenuItem => {
    if ('type' in item) {
      if (item.type === 'divider') return { type: 'divider', key: `divider-${index}` }
      return {
        type: 'group',
        key: `group-${item.label}`,
        label: item.label,
        children: item.children.map(toMenuItem),
      }
    }
    if ('children' in item)
      return {
        key: item.key,
        label: item.label,
        icon: itemIcon(item.icon, item.label, collapsed, item.badge, item.badgeTone),
        children: item.children.map(toMenuItem),
      }
    return {
      key: item.key,
      disabled: item.disabled,
      icon: item.icon && itemIcon(item.icon, item.label, collapsed, item.badge, item.badgeTone),
      label: linkLabel(item, item.key === selectedKey, onSelect),
    }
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
              </>
            ) : (
              <Icon name="collapse" />
            )}
          </button>
        )}
      </div>
      <nav className={styles.nav} aria-label="Điều hướng chính">
        <Menu
          mode="inline"
          inlineCollapsed={collapsed}
          selectedKeys={[selectedKey]}
          openKeys={openKeys}
          onOpenChange={(keys) => setOpenKeys(keys as string[])}
          items={items.map(toMenuItem)}
          className={styles.menu}
        />
      </nav>
      {account && <SidebarAccount account={account} collapsed={collapsed} />}
    </aside>
  )
}
