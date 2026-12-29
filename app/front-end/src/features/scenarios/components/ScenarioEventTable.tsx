import { useMemo } from 'react'
import clsx from 'clsx'
import { Button } from '@/shared/ui/Button'
import { Table, type TableColumn } from '@/shared/ui/Table'
import { eventTypeLabel, formatTimeRange, targetLabel } from '../model/labels'
import type { ScenarioEvent } from '../model/types'

/** Sự kiện của một kịch bản ít, loader lấy một lần 100 dòng nên bảng này chỉ có một trang. */
export const EVENT_PAGE_SIZE = 100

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
  const columns: TableColumn<ScenarioEvent>[] = useMemo(
    () => [
      {
        key: 'starts_at',
        header: 'Khung giờ',
        cell: (event) => (
          <span className="font-semibold text-ink tabular-nums">
            {formatTimeRange(event.starts_at, event.ends_at)}
          </span>
        ),
      },
      {
        key: 'event_type_code',
        header: 'Loại',
        // Nhãn từ API đáng tin hơn bảng tra trong code; thiếu thì mới tra.
        cell: (event) => event.event_type_name || eventTypeLabel(event.event_type_code),
      },
      {
        key: 'name',
        header: 'Tên',
        cell: (event) => event.name ?? <span className="text-sm text-muted">Chưa đặt tên</span>,
      },
      {
        key: 'target',
        header: 'Phạm vi',
        cell: (event) => <span className="text-sm text-ink-soft">{targetLabel(event)}</span>,
      },
      {
        key: 'is_active',
        header: 'Trạng thái',
        cell: (event) => (
          <span
            className={clsx(
              'inline-block rounded-3xl px-2.5 py-0.5 text-sm font-semibold',
              event.is_active ? 'bg-tint text-action' : 'bg-hover text-muted',
            )}
          >
            {event.is_active ? 'Đang bật' : 'Đang tắt'}
          </span>
        ),
      },
      {
        key: 'actions',
        header: 'Thao tác',
        align: 'right',
        cell: (event) => {
          const busy = busyId === event.id
          return (
            <div className="flex justify-end gap-1">
              <Button tone="ghost" disabled={busy} onClick={() => onEdit(event)}>
                Sửa
              </Button>
              <Button
                tone="ghost"
                disabled={busy}
                onClick={() => onDelete(event)}
                className="text-danger"
              >
                Xóa
              </Button>
            </div>
          )
        },
      },
    ],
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
