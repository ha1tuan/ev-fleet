// Danh sách mục của sidebar. Thêm màn hình mới = thêm một object vào đây.
export const navItems = (pending) => [
  { key: 'overview', label: 'Tổng quan', icon: 'home' },
  { key: 'map', label: 'Bản đồ', icon: 'pin' },
  {
    type: 'group', label: 'Điều phối', children: [
      { key: 'proposals', label: 'Đề xuất', icon: 'sparkle', badge: pending },
      { key: 'incidents', label: 'Sự cố', icon: 'warning', badge: 2, badgeTone: 'danger' },
      { key: 'reservations', label: 'Giữ chỗ', icon: 'clock' },
    ],
  },
  {
    type: 'group', label: 'Phân tích', children: [
      {
        key: 'station', label: 'Trạm', icon: 'station', children: [
          { key: 'stations', label: 'Danh sách trạm' },
          { key: 'scorecards', label: 'Đánh giá trạm' },
        ],
      },
      { key: 'demand', label: 'Dự báo nhu cầu', icon: 'chart' },
      {
        key: 'plan', label: 'Kế hoạch', icon: 'calendar', children: [
          { key: 'planning', label: 'Mở thêm trạm' },
          { key: 'scenarios', label: 'Kịch bản' },
        ],
      },
    ],
  },
  {
    type: 'group', label: 'Thiết lập', children: [
      { key: 'thresholds', label: 'Ngưỡng cảnh báo', icon: 'sliders' },
      { key: 'decisions', label: 'Nhật ký quyết định', icon: 'note' },
    ],
  },
]
