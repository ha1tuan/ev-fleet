import type { SidebarItem } from './types'

/** Khóa của mục cha chứa mục đang chọn, để tự mở danh sách con. */
export function findParentKey(items: SidebarItem[], selectedKey: string): string | undefined {
  for (const item of items) {
    if ('type' in item) {
      const found = item.type === 'group' ? findParentKey(item.children, selectedKey) : undefined
      if (found) return found
    } else if ('children' in item && item.children.some((child) => child.key === selectedKey)) {
      return item.key
    }
  }
  return undefined
}


