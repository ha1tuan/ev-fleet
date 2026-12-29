import type { ReactNode } from 'react'
import { Pagination, Table as AntTable } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import clsx from 'clsx'
import { Link, useNavigate } from 'react-router'
import { formatNumber } from '@/shared/lib/format'
import { PAGE_SIZES } from '@/shared/lib/pageSize'
import { Icon } from '@/shared/ui/Icon'
import type { TableColumn } from './columns'
import styles from './Table.module.scss'

type Sort = {
  by: string
  dir: 'asc' | 'desc'
  /** Đường dẫn khi bấm vào tiêu đề cột. */
  link: (by: string, dir: 'asc' | 'desc') => string
}

type Props<T> = {
  columns: TableColumn<T>[]
  rows: T[]
  rowKey: (row: T) => string
  page: number
  pageSize: number
  total: number
  pageLink: (page: number) => string
  /** Khai thì hiện ô chọn số dòng mỗi trang. Không khai thì số dòng cố định. */
  pageSizeLink?: (pageSize: number) => string
  /** Bỏ cột STT. Mặc định là có. */
  noIndex?: boolean
  /** Sắp xếp phía máy chủ; cột nào sắp xếp được thì khai `sortBy`. */
  sort?: Sort
  /** Chữ hiện khi không có dòng nào. */
  empty?: string
  className?: string
}

function SortHeader({ sort, by, children }: { sort: Sort; by: string; children: ReactNode }) {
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
 * Bảng dùng chung của antd: cột STT, phân trang, sắp xếp theo cột. Dữ liệu và thứ tự do backend
 * quyết, component này chỉ vẽ. Trang và cột sắp xếp nằm trên URL nên mọi thao tác là một link.
 */
export function Table<T>({
  columns,
  rows,
  rowKey,
  page,
  pageSize,
  total,
  pageLink,
  pageSizeLink,
  noIndex = false,
  sort,
  empty = 'Chưa có dữ liệu',
  className,
}: Props<T>) {
  const navigate = useNavigate()
  const lastPage = Math.max(1, Math.ceil(total / pageSize))
  const current = Math.min(Math.max(page, 1), lastPage)
  // Số thứ tự tính theo trang, không phải theo mảng `rows`, nên trang 2 bắt đầu từ 21.
  const offset = (current - 1) * pageSize

  const indexColumn: TableColumn<T> = {
    key: 'stt',
    header: 'STT',
    align: 'number',
    width: 64,
    cell: () => null,
  }
  const all = noIndex ? columns : [indexColumn, ...columns]

  const antColumns: ColumnsType<T> = all.map((column) => ({
    key: column.key,
    title:
      sort && column.sortBy ? (
        <SortHeader sort={sort} by={column.sortBy}>
          {column.header}
        </SortHeader>
      ) : (
        column.header
      ),
    align: column.align === undefined ? undefined : 'right',
    className: column.align === 'number' ? 'tabular-nums' : undefined,
    width: column.width,
    onHeaderCell: () =>
      sort && column.sortBy === sort.by
        ? ({ 'aria-sort': sort.dir === 'asc' ? 'ascending' : 'descending' } as object)
        : {},
    render: (_: unknown, row: T, index: number) =>
      column.key === 'stt' ? (
        <span data-index-cell="true" className="text-muted">
          {offset + index + 1}
        </span>
      ) : (
        column.cell(row)
      ),
  }))

  const sizeOptions = PAGE_SIZES.map((size) => ({ value: size, label: `${size} dòng` }))

  const first = total === 0 ? 0 : offset + 1
  const last = Math.min(current * pageSize, total)
  const countText =
    total === 0
      ? 'Không có dòng nào'
      : `${formatNumber(first)}–${formatNumber(last)} trên ${formatNumber(total)}`

  return (
    <div className={clsx('flex min-h-0 flex-col gap-3', className)}>
      {/* Khung cuộn riêng của bảng, để phần đầu trang và thanh phân trang luôn đứng yên. */}
      <div className={clsx('min-h-0 flex-1 overflow-auto', styles.scroll)}>
        <AntTable<T>
          columns={antColumns}
          dataSource={rows}
          rowKey={rowKey}
          size="middle"
          locale={{ emptyText: empty }}
          // Backend đã cắt sẵn một trang: để antd tự phân trang là nó cắt tiếp, mất dòng.
          pagination={false}
        />
      </div>
      {lastPage > 1 || pageSizeLink ? (
        <Pagination
          align="end"
          current={current}
          pageSize={pageSize}
          total={total}
          showSizeChanger={pageSizeLink ? { options: sizeOptions } : false}
          // Mỗi số trang là một link; onChange chỉ để bấm vào phần ô ngoài chữ cũng chuyển trang.
          // Đổi số dòng mỗi trang cũng chạy qua đây, nên phải tách hai việc ra.
          onChange={(target, size) =>
            navigate(size !== pageSize && pageSizeLink ? pageSizeLink(size) : pageLink(target))
          }
          showTotal={() => countText}
          itemRender={(target, type, element) => {
            if (type === 'page')
              return (
                <Link to={pageLink(target)} aria-label={`Trang ${target}`}>
                  {target}
                </Link>
              )
            if (type !== 'prev' && type !== 'next') return element
            const label = type === 'prev' ? 'Trang trước' : 'Trang sau'
            const off = type === 'prev' ? current <= 1 : current >= lastPage
            if (off) return element
            return (
              <Link
                to={pageLink(target)}
                aria-label={label}
                // Thẻ a không có sẵn cách căn giữa như nút của antd nên phải tự căn.
                className="ant-pagination-item-link inline-flex size-full items-center justify-center"
              >
                {/* Cùng hình mũi nhọn với nút antd vẽ khi bị khóa, để hai nút không lệch nhau. */}
                <Icon
                  name="chevronDown"
                  className={clsx('size-3', type === 'prev' ? 'rotate-90' : '-rotate-90')}
                />
              </Link>
            )
          }}
        />
      ) : (
        <p className="text-sm text-muted">{countText}</p>
      )}
    </div>
  )
}
