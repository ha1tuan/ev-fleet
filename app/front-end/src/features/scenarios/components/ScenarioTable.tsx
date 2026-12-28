import { useMemo } from 'react'
import clsx from 'clsx'
import { Link } from 'react-router'
import { formatDate, formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'
import { Table, tableColumnHelper } from '@/shared/ui/Table'
import { PAGE_SIZE, scenarioLink, type ScenarioQueryState } from '../model/adminQuery'
import type { Scenario } from '../model/types'

const helper = tableColumnHelper<Scenario>()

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
  const columns = useMemo(
    () =>
      helper.columns([
        helper.accessor('name', {
          header: 'Tên kịch bản',
          meta: { sortBy: 'name' },
          cell: ({ row }) => (
            <Link
              to={scenarioLink(query, { scenario: row.original.id })}
              className="font-semibold text-action underline-offset-2 hover:underline"
            >
              {row.original.name}
            </Link>
          ),
        }),
        helper.accessor('code', {
          header: 'Mã',
          cell: ({ getValue }) => <code className="text-sm text-ink-soft">{getValue()}</code>,
        }),
        helper.accessor('context_name', {
          header: 'Bối cảnh',
          cell: ({ getValue }) => <span className="text-sm text-ink-soft">{getValue()}</span>,
        }),
        helper.accessor('trip_count', {
          header: 'Số cuốc',
          meta: { sortBy: 'trip_count', align: 'number' },
          cell: ({ getValue }) => formatNumber(getValue()),
        }),
        helper.accessor('vehicle_total', {
          header: 'Số xe',
          meta: { align: 'number' },
          cell: ({ getValue }) => formatNumber(getValue()),
        }),
        helper.accessor('ward_count', {
          header: 'Vùng',
          cell: ({ getValue }) => (
            <span className="text-sm text-ink-soft">
              {/* Không có phường nào nghĩa là kịch bản áp cho cả thành phố. */}
              {getValue() > 0 ? `${formatNumber(getValue())} phường` : 'Cả Hà Nội'}
            </span>
          ),
        }),
        helper.accessor('event_count', {
          header: 'Sự kiện',
          meta: { align: 'number' },
          cell: ({ getValue }) => formatNumber(getValue()),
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
        helper.accessor('updated_at', {
          header: 'Cập nhật',
          meta: { sortBy: 'updated_at' },
          cell: ({ getValue }) => <span className="text-sm text-ink-soft">{formatDate(getValue())}</span>,
        }),
        helper.display({
          id: 'actions',
          header: 'Thao tác',
          meta: { align: 'right' },
          cell: ({ row }) => {
            const scenario = row.original
            const busy = busyId === scenario.id
            return (
              <div className="flex justify-end gap-1">
                <Button tone="ghost" disabled={busy} onClick={() => onEdit(scenario)}>
                  Sửa
                </Button>
                <Button tone="ghost" disabled={busy} onClick={() => onToggleActive(scenario)}>
                  {scenario.is_active ? 'Tắt' : 'Bật'}
                </Button>
                <Button
                  tone="ghost"
                  disabled={busy}
                  onClick={() => onDelete(scenario)}
                  className="text-danger"
                >
                  Xóa
                </Button>
              </div>
            )
          },
        }),
      ]),
    [query, busyId, onEdit, onToggleActive, onDelete],
  )

  return (
    <Table
      columns={columns}
      rows={rows}
      rowKey={(scenario) => scenario.id}
      page={query.page}
      pageSize={PAGE_SIZE}
      total={total}
      pageLink={(page) => scenarioLink(query, { page })}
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
