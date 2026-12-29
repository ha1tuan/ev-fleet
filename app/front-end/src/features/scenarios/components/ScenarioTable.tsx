import { useMemo } from 'react'
import clsx from 'clsx'
import { Link } from 'react-router'
import { formatDate, formatNumber } from '@/shared/lib/format'
import { RowAction } from '@/shared/ui/RowAction'
import { Table, type TableColumn } from '@/shared/ui/Table'
import { scenarioLink, type ScenarioQueryState } from '../model/adminQuery'
import type { Scenario } from '../model/types'

type Props = {
  query: ScenarioQueryState
  rows: Scenario[]
  total: number
  /** Đang chạy một thao tác ghi: khóa nút để không bấm hai lần. */
  busyId?: string
  empty: string
  onEdit: (scenario: Scenario) => void
  onToggleActive: (scenario: Scenario) => void
  onDelete: (scenario: Scenario) => void
}

export function ScenarioTable({
  query,
  rows,
  total,
  busyId,
  empty,
  onEdit,
  onToggleActive,
  onDelete,
}: Props) {
  const columns: TableColumn<Scenario>[] = useMemo(
    () => [
      {
        key: 'name',
        header: 'Tên kịch bản',
        sortBy: 'name',
        cell: (scenario) => (
          <Link
            to={scenarioLink(query, { scenario: scenario.id })}
            className="font-semibold text-action underline-offset-2 hover:underline"
          >
            {scenario.name}
          </Link>
        ),
      },
      {
        key: 'code',
        header: 'Mã',
        cell: (scenario) => <code className="text-sm text-ink-soft">{scenario.code}</code>,
      },
      {
        key: 'context_name',
        header: 'Bối cảnh',
        cell: (scenario) => <span className="text-sm text-ink-soft">{scenario.context_name}</span>,
      },
      {
        key: 'trip_count',
        header: 'Số cuốc',
        sortBy: 'trip_count',
        align: 'number',
        cell: (scenario) => formatNumber(scenario.trip_count),
      },
      {
        key: 'vehicle_total',
        header: 'Số xe',
        align: 'number',
        cell: (scenario) => formatNumber(scenario.vehicle_total),
      },
      {
        key: 'ward_count',
        header: 'Vùng',
        cell: (scenario) => (
          <span className="text-sm text-ink-soft">
            {/* Không có phường nào nghĩa là kịch bản áp cho cả thành phố. */}
            {scenario.ward_count > 0 ? `${formatNumber(scenario.ward_count)} phường` : 'Cả Hà Nội'}
          </span>
        ),
      },
      {
        key: 'event_count',
        header: 'Sự kiện',
        align: 'number',
        cell: (scenario) => formatNumber(scenario.event_count),
      },
      {
        key: 'is_active',
        header: 'Trạng thái',
        cell: (scenario) => (
          <span
            className={clsx(
              'inline-block rounded-3xl px-2.5 py-0.5 text-sm font-semibold',
              scenario.is_active ? 'bg-tint text-action' : 'bg-hover text-muted',
            )}
          >
            {scenario.is_active ? 'Đang bật' : 'Đang tắt'}
          </span>
        ),
      },
      {
        key: 'updated_at',
        header: 'Cập nhật',
        sortBy: 'updated_at',
        cell: (scenario) => (
          <span className="text-sm text-ink-soft">{formatDate(scenario.updated_at)}</span>
        ),
      },
      {
        key: 'actions',
        header: 'Thao tác',
        align: 'right',
        cell: (scenario) => {
          const busy = busyId === scenario.id
          return (
            <div className="flex justify-end gap-0.5">
              <RowAction icon="edit" label="Sửa kịch bản" disabled={busy} onClick={() => onEdit(scenario)} />
              <RowAction
                icon="power"
                label={scenario.is_active ? 'Tắt kịch bản' : 'Bật kịch bản'}
                disabled={busy}
                onClick={() => onToggleActive(scenario)}
              />
              <RowAction icon="trash" label="Xóa kịch bản" danger disabled={busy} onClick={() => onDelete(scenario)} />
            </div>
          )
        },
      },
    ],
    [query, busyId, onEdit, onToggleActive, onDelete],
  )

  return (
    <Table
      columns={columns}
      rows={rows}
      rowKey={(scenario) => scenario.id}
      page={query.page}
      pageSize={query.page_size}
      total={total}
      pageLink={(page) => scenarioLink(query, { page })}
      pageSizeLink={(page_size) => scenarioLink(query, { page_size })}
      sort={{
        by: query.sort_by,
        dir: query.sort_dir,
        link: (by, dir) =>
          scenarioLink(query, { sort_by: by as ScenarioQueryState['sort_by'], sort_dir: dir }),
      }}
      empty={empty}
    />
  )
}
