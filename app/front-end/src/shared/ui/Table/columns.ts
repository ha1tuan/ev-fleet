import type { ReactNode } from 'react'

/**
 * Khai cột cho `<Table>`.
 * - `sortBy`: tên cột gửi lên máy chủ khi bấm tiêu đề. Không khai thì cột không sắp xếp được.
 * - `align: 'number'`: căn phải và cho chữ số đều bề ngang (`tabular-nums`), dùng cho cột số.
 * - `align: 'right'`: chỉ căn phải, dùng cho cột nút.
 */
export type TableColumn<T> = {
  key: string
  header: ReactNode
  cell: (row: T) => ReactNode
  sortBy?: string
  align?: 'right' | 'number'
  width?: number | string
}
