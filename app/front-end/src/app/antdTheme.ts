import type { ThemeConfig } from 'antd'

/**
 * Theme của antd dựng theo docs/design-system.md: antd không đọc được `var(--color-*)` của
 * Tailwind nên giá trị phải chép sang đây. Đổi token trong `global.css` thì sửa cả file này.
 */
export const antdTheme: ThemeConfig = {
  token: {
    colorPrimary: '#187173',
    colorLink: '#187173',
    colorLinkHover: '#125a5c',
    colorError: '#b91c1c',
    colorSuccess: '#15803d',
    colorWarning: '#e0a100',
    colorText: '#374151',
    colorTextSecondary: '#4b5563',
    colorTextTertiary: '#6b7280',
    colorTextHeading: '#111827',
    colorBorder: '#d1d5db',
    colorBorderSecondary: '#e5e7eb',
    colorBgLayout: '#f9fafb',
    borderRadius: 8,
    fontFamily: "'Montserrat', system-ui, sans-serif",
    fontSize: 14,
    controlHeight: 36,
  },
  components: {
    // Nhãn của form đậm như các màn hình khác trong hệ.
    Form: { labelColor: '#374151', labelFontSize: 14, verticalLabelPadding: '0 0 4px' },
    Modal: { titleFontSize: 18 },
    Table: { headerBg: '#ffffff', headerColor: '#6b7280' },
    // Thanh bên: mục đang chọn tô nền tint, chữ màu action, đúng như hệ thiết kế.
    Menu: {
      itemBg: '#ffffff',
      subMenuItemBg: '#ffffff',
      itemColor: '#374151',
      itemHoverBg: '#f3f4f6',
      itemSelectedBg: '#d4f2f2',
      itemSelectedColor: '#187173',
      itemBorderRadius: 8,
      groupTitleColor: '#6b7280',
      groupTitleFontSize: 12,
      iconSize: 20,
      collapsedIconSize: 20,
      // Thanh bên thu gọn rộng 80px, trừ padding 8px mỗi bên của khung cuộn còn 64px.
      // Để mặc định 90px thì menu tràn ra ngoài và icon lệch khỏi giữa.
      collapsedWidth: 64,
    },
  },
}
