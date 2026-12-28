import { useMemo } from 'react'
import clsx from 'clsx'
import { Button } from '@/shared/ui/Button'
import { Table, tableColumnHelper } from '@/shared/ui/Table'
import { eventTypeLabel, formatTimeRange, targetLabel } from '../model/labels'
import type { ScenarioEvent } from '../model/types'

/** Sự kiện của một kịch bản ít, loader lấy một lần 100 dòng nên bảng này chỉ có một trang. */
export const EVENT_PAGE_SIZE = 100

const helper = tableColumnHelper<ScenarioEvent>()

type Props = {
  rows: ScenarioEvent[]
  total: number
  /** Đang chạy một thao tác ghi trên dòng này: khóa nút để không bấm hai lần. */
  busyId?: string
  empty: string
  onEdit: (event: ScenarioEvent) => void
  onDelete: (event: ScenarioEvent) => void
}

export function ScenarioEventTable({ rows, total, busyId, empty, onEdit, onDelete }: Props) {
  const columns = useMemo(
    () =>
      helper.columns([
        helper.accessor('starts_at', {
          header: 'Khung giờ',
          cell: ({ row }) => (
            <span className="font-semibold text-ink tabular-nums">
              {formatTimeRange(row.original.starts_at, row.original.ends_at)}
            </span>
          ),
        }),
        helper.accessor('event_type_code', {
          header: 'Loại',
          // Nhãn từ API đáng tin hơn bảng tra trong code; thiếu thì mới tra.
          cell: ({ row }) => row.original.event_type_name || eventTypeLabel(row.original.event_type_code),
        }),
        helper.accessor('name', {
          header: 'Tên',
          cell: ({ getValue }) =>
            getValue() ?? <span className="text-sm text-muted">Chưa đặt tên</span>,
        }),
        helper.display({
          id: 'target',
          header: 'Phạm vi',
          cell: ({ row }) => <span className="text-sm text-ink-soft">{targetLabel(row.original)}</span>,
        }),
        helper.accessor('is_active', {
          header: 'Trạng thái',
          cell: ({ getValue }) => (
            <span
              className={clsx(
                'inline-block rounded-3xl px-2.5 py-0.5 text-sm font-semibold',
                getValue() ? 'bg-tint text-action' : 'bg-hover text-muted',
              )}
            >
              {getValue() ? 'Đang bật' : 'Đang tắt'}
            </span>
          ),
        }),
        helper.display({
          id: 'actions',
          header: 'Thao tác',
          meta: { align: 'right' },
          cell: ({ row }) => {
            const item = row.original
            const busy = busyId === item.id
            return (
              <div className="flex justify-end gap-1">
                <Button tone="ghost" disabled={busy} onClick={() => onEdit(item)}>
                  Sửa
                </Button>
                <Button tone="ghost" disabled={busy} onClick={() => onDelete(item)} className="text-danger">
                  Xóa
                </Button>
              </div>
            )
          },
        }),
      ]),
    [busyId, onEdit, onDelete],
  )

  return (
    <Table
      columns={columns}
      rows={rows}
      rowKey={(item) => item.id}
      page={1}
      pageSize={EVENT_PAGE_SIZE}
      total={total}
      // Chỉ có một trang nên không có link trang nào; thanh phân trang chỉ hiện dòng đếm.
      pageLink={() => ''}
      empty={empty}
    />
  )
}
