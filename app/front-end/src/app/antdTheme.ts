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
  },
}
