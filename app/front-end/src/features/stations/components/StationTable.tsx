import { useMemo } from 'react'
import clsx from 'clsx'
import { Link } from 'react-router'
import { formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'
import { Table, tableColumnHelper } from '@/shared/ui/Table'
import { adminLink, PAGE_SIZE, type AdminGroup, type AdminQuery } from '../model/adminQuery'
import { statusLabel } from '../model/stationText'
import type { StationListItem } from '../model/types'

const statusTone: Record<string, string> = {
  operational: 'bg-tint text-action',
  maintenance: 'bg-hover text-ink-soft',
  planned: 'bg-hover text-ink-soft',
  closed: 'bg-hover text-muted',
}

const helper = tableColumnHelper<StationListItem>()

type Props = {
  group: AdminGroup
  query: AdminQuery
  rows: StationListItem[]
  total: number
  /** Đang chạy một thao tác ghi: khóa nút để không bấm hai lần. */
  busyId?: string
  empty: string
  onEdit: (station: StationListItem) => void
  onToggleStatus: (station: StationListItem) => void
  onDelete: (station: StationListItem) => void
}

export function StationTable({
  group,
  query,
  rows,
  total,
  busyId,
  empty,
  onEdit,
  onToggleStatus,
  onDelete,
}: Props) {
  const amountLabel = group.kind === 'swap' ? 'Pin sẵn sàng' : 'Cổng trống'

  const columns = useMemo(
    () =>
      helper.columns([
      helper.accessor('name', {
        header: 'Tên trạm',
        meta: { sortBy: 'name' },
        cell: ({ row }) => (
          <Link
            to={adminLink(group.key, query, { station: row.original.id })}
            className="font-semibold text-action underline-offset-2 hover:underline"
          >
            {row.original.name?.trim() || 'Chưa có tên'}
          </Link>
        ),
      }),
      helper.accessor('status', {
        header: 'Trạng thái',
        cell: ({ getValue }) => (
          <span
            className={clsx(
              'inline-block rounded-3xl px-2.5 py-0.5 text-sm font-semibold',
              statusTone[getValue()],
            )}
          >
            {statusLabel[getValue()]}
          </span>
        ),
      }),
      helper.accessor('address', {
        header: 'Địa chỉ',
        cell: ({ getValue }) => <span className="text-sm text-ink-soft">{getValue() ?? '—'}</span>,
      }),
      helper.accessor('free', {
        header: amountLabel,
        meta: { sortBy: 'free', align: 'number' },
        cell: ({ getValue }) => formatNumber(getValue()),
      }),
      helper.display({
        id: 'actions',
        header: 'Thao tác',
        meta: { align: 'right' },
        cell: ({ row }) => {
          const station = row.original
          const busy = busyId === station.id
          return (
            <div className="flex justify-end gap-1">
              <Button tone="ghost" disabled={busy} onClick={() => onEdit(station)}>
                Sửa
              </Button>
              <Button tone="ghost" disabled={busy} onClick={() => onToggleStatus(station)}>
                {station.status === 'operational' ? 'Đóng' : 'Mở'}
              </Button>
              <Button
                tone="ghost"
                disabled={busy}
                onClick={() => onDelete(station)}
                className="text-danger"
              >
                Xóa
              </Button>
            </div>
          )
        },
      }),
      ]),
    [group.key, query, amountLabel, busyId, onEdit, onToggleStatus, onDelete],
  )

  return (
    <Table
      columns={columns}
      rows={rows}
      rowKey={(station) => station.id}
      page={query.page}
      pageSize={PAGE_SIZE}
      total={total}
      pageLink={(page) => adminLink(group.key, query, { page })}
      sort={{
        by: query.sort_by,
        dir: query.sort_dir,
        link: (by, dir) =>
          adminLink(group.key, query, { sort_by: by as AdminQuery['sort_by'], sort_dir: dir }),
      }}
      empty={empty}
    />
  )
}
