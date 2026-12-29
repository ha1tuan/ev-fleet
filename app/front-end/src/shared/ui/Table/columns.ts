import { createColumnHelper, tableFeatures } from '@tanstack/react-table'
import type { ColumnDef, RowData } from '@tanstack/react-table'

/**
 * Bảng chỉ cần phần lõi của react-table: dữ liệu đã được backend phân trang và sắp xếp sẵn,
 * nên không bật rowPaginationFeature hay rowSortingFeature — bật lên sẽ cắt và sắp xếp lại
 * đúng một trang đang cầm trên tay, tức là sai.
 */
export const tableCore = tableFeatures({})
export type TableCore = typeof tableCore

export type TableColumn<T extends RowData> = ColumnDef<TableCore, T, any>

/** Khai cột cho `<Table>`. Gọi một lần ngoài component. */
export const tableColumnHelper = <T extends RowData,>() => createColumnHelper<TableCore, T>()

/**
 * Khai trong `meta` của cột.
 * - `sortBy`: tên cột gửi lên máy chủ khi bấm tiêu đề. Không khai thì cột không sắp xếp được.
 * - `align: 'number'`: căn phải và cho chữ số đều bề ngang (`tabular-nums`), dùng cho cột số.
 * - `align: 'right'`: chỉ căn phải, dùng cho cột nút.
 */
export type ColumnMeta = { sortBy?: string; align?: 'right' | 'number' }
