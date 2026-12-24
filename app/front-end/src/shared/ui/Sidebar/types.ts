import type { IconName } from '@/shared/ui/Icon'

type Common = {
  key: string
  label: string
  badge?: number
  badgeTone?: 'brand' | 'danger'
}

/** Mục bấm để chuyển trang. */
export type SidebarLink = Common & { to: string; icon?: IconName; disabled?: boolean }
/** Mục cha, bấm để mở danh sách con. */
export type SidebarMenu = Common & { icon: IconName; children: SidebarLink[] }
export type SidebarEntry = (SidebarLink & { icon: IconName }) | SidebarMenu
/** Nhóm có tiêu đề, không bấm được. */
export type SidebarGroup = { type: 'group'; label: string; children: SidebarEntry[] }
export type SidebarDivider = { type: 'divider' }

/** Tài khoản đang dùng, hiện ở chân thanh bên. */
export type SidebarAccountInfo = { name: string; detail?: string }

export type SidebarItem = SidebarEntry | SidebarGroup | SidebarDivider
