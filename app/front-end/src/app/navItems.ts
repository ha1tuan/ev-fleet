import { adminGroups } from '@/features/stations'
import type { SidebarItem } from '@/shared/ui/Sidebar'

/** Thêm màn hình mới: thêm một object ở đây và một route trong router.tsx. */
export const navItems = (openProposals: number): SidebarItem[] => [
  { key: 'overview', label: 'Tổng quan', icon: 'home', to: '/' },
  { key: 'map', label: 'Bản đồ', icon: 'pin', to: '/map' },
  {
    type: 'group',
    label: 'Điều phối',
    children: [
      { key: 'proposals', label: 'Đề xuất', icon: 'sparkle', to: '/proposals', badge: openProposals },
      { key: 'incidents', label: 'Sự cố', icon: 'warning', to: '/incidents' },
      { key: 'reservations', label: 'Giữ chỗ', icon: 'clock', to: '/reservations' },
    ],
  },
  {
    type: 'group',
    label: 'Phân tích',
    children: [
      {
        key: 'station-menu',
        label: 'Trạm',
        icon: 'station',
        children: [
          // Mỗi nhóm trạm một trang quản lý riêng.
          ...adminGroups.map((group) => ({
            key: `stations-${group.key}`,
            label: group.title,
            to: `/stations/${group.key}`,
          })),
          { key: 'scorecards', label: 'Đánh giá trạm', to: '/scorecards' },
        ],
      },
      { key: 'demand', label: 'Dự báo nhu cầu', icon: 'chart', to: '/demand' },
      {
        key: 'plan-menu',
        label: 'Kế hoạch',
        icon: 'calendar',
        children: [
          { key: 'planning', label: 'Mở thêm trạm', to: '/planning' },
          { key: 'scenarios', label: 'Kịch bản', to: '/scenarios' },
        ],
      },
    ],
  },
  {
    type: 'group',
    label: 'Thiết lập',
    children: [
      { key: 'thresholds', label: 'Ngưỡng cảnh báo', icon: 'sliders', to: '/thresholds' },
      { key: 'decisions', label: 'Nhật ký quyết định', icon: 'note', to: '/decisions' },
    ],
  },
]

/** Màn hình có trong menu nhưng chưa làm. Làm xong màn hình nào thì xóa khỏi đây. */
export const plannedScreens = [
  'proposals', 'incidents', 'reservations', 'scorecards',
  'demand', 'planning', 'scenarios', 'thresholds', 'decisions',
]

export const navKeyOf = (pathname: string) => {
  // Ba trang quản lý trạm nằm cùng dưới /stations nên phải lấy cả đoạn thứ hai.
  const [, first, second] = pathname.split('/')
  if (first === 'stations' && second) return `stations-${second}`
  return first || 'overview'
}
