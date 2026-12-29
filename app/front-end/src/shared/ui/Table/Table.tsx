import { FlexRender, useTable } from '@tanstack/react-table'
import type { RowData } from '@tanstack/react-table'
import clsx from 'clsx'
import { Link } from 'react-router'
import { Icon } from '@/shared/ui/Icon'
import { tableCore, type ColumnMeta, type TableColumn } from './columns'
import { Pagination } from './Pagination'
import { rowOffsetOf } from './pageNumbers'

type Sort = {
  by: string
  dir: 'asc' | 'desc'
  /** Đường dẫn khi bấm vào tiêu đề cột. */
  link: (by: string, dir: 'asc' | 'desc') => string
}

type Props<T extends RowData> = {
  columns: TableColumn<T>[]
  rows: T[]
  rowKey: (row: T) => string
  page: number
  pageSize: number
  total: number
  pageLink: (page: number) => string
  /** Bỏ cột STT. Mặc định là có. */
  noIndex?: boolean
  /** Sắp xếp phía máy chủ; cột nào sắp xếp được thì khai `meta.sortBy`. */
  sort?: Sort
  /** Chữ hiện khi không có dòng nào. */
  empty?: string
  className?: string
}

const headerClass = 'px-3 py-2 font-semibold'
const cellClass = 'px-3 py-2'

function SortHeader({ sort, by, children }: { sort: Sort; by: string; children: React.ReactNode }) {
  const active = sort.by === by
  const next = active && sort.dir === 'asc' ? 'desc' : 'asc'
  return (
    <Link
      to={sort.link(by, next)}
      className="inline-flex items-center gap-1 font-semibold hover:text-action"
    >
      {children}
      {active && (
        <Icon name="chevronDown" className={clsx('size-5', sort.dir === 'asc' && 'rotate-180')} />
      )}
    </Link>
  )
}

/**
 * Bảng dùng chung: cột STT, phân trang, sắp xếp theo cột. Dữ liệu và thứ tự do backend quyết,
 * component này chỉ vẽ. Trang và cột sắp xếp nằm trên URL nên mọi thao tác là một link.
 */
export function Table<T extends RowData>({
  columns,
  rows,
  rowKey,
  page,
  pageSize,
  total,
  pageLink,
  noIndex = false,
  sort,
  empty = 'Chưa có dữ liệu',
  className,
}: Props<T>) {
  const offset = rowOffsetOf(page, pageSize)
  const indexColumn: TableColumn<T> = {
    id: 'stt',
    header: 'STT',
    // Số thứ tự tính theo trang, không phải theo mảng `rows`, nên trang 2 bắt đầu từ 21.
    cell: ({ row }) => offset + row.index + 1,
    meta: { align: 'number' },
  }
  const table = useTable({
    features: tableCore,
    columns: noIndex ? columns : [indexColumn, ...columns],
    data: rows,
  })
  const columnCount = table.getAllLeafColumns().length

  return (
    <div className={clsx('flex flex-col gap-3', className)}>
      <table className="w-full border-collapse text-left">
        <thead className="border-b border-line text-sm text-muted">
          {table.getHeaderGroups().map((group) => (
            <tr key={group.id}>
              {group.headers.map((header) => {
                const meta = header.column.columnDef.meta as ColumnMeta | undefined
                const sortBy = meta?.sortBy
                const right = meta?.align !== undefined
                const active = sort && sortBy === sort.by
                return (
                  <th
                    key={header.id}
                    scope="col"
                    aria-sort={
                      active ? (sort.dir === 'asc' ? 'ascending' : 'descending') : undefined
                    }
                    className={clsx(headerClass, right && 'text-right')}
                  >
                    {sort && sortBy ? (
                      <SortHeader sort={sort} by={sortBy}>
                        <FlexRender header={header} />
                      </SortHeader>
                    ) : (
                      <FlexRender header={header} />
                    )}
                  </th>
                )
              })}
            </tr>
          ))}
        </thead>

        <tbody>
          {rows.length === 0 ? (
            <tr>
              <td colSpan={columnCount} className="px-3 py-8 text-center text-muted">
                {empty}
              </td>
            </tr>
          ) : (
            table.getRowModel().rows.map((row) => (
              <tr
                key={rowKey(row.original)}
                className="border-b border-line last:border-0 hover:bg-hover"
              >
                {row.getAllCells().map((cell) => {
                  const meta = cell.column.columnDef.meta as ColumnMeta | undefined
                  return (
                    <td
                      key={cell.id}
                      className={clsx(
                        cellClass,
                        meta?.align !== undefined && 'text-right',
                        meta?.align === 'number' && 'tabular-nums',
                        cell.column.id === 'stt' && 'w-12 text-muted',
                      )}
                    >
                      <FlexRender cell={cell} />
                    </td>
                  )
                })}
              </tr>
            ))
          )}
        </tbody>
      </table>

      <Pagination page={page} pageSize={pageSize} total={total} pageLink={pageLink} />
    </div>
  )
}
