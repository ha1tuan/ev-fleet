import clsx from 'clsx'
import { Link } from 'react-router'
import { formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'
import { Icon } from '@/shared/ui/Icon'
import { adminLink, type AdminGroup, type AdminQuery } from '../model/adminQuery'
import { statusLabel } from '../model/stationText'
import type { StationListItem } from '../model/types'

const statusTone: Record<string, string> = {
  operational: 'bg-tint text-action',
  maintenance: 'bg-hover text-ink-soft',
  planned: 'bg-hover text-ink-soft',
  closed: 'bg-hover text-muted',
}

type Props = {
  group: AdminGroup
  query: AdminQuery
  rows: StationListItem[]
  /** Đang chạy một thao tác ghi: khóa nút để không bấm hai lần. */
  busyId?: string
  onEdit: (station: StationListItem) => void
  onToggleStatus: (station: StationListItem) => void
  onDelete: (station: StationListItem) => void
}

function SortLink({ group, query, by, children }: {
  group: AdminGroup
  query: AdminQuery
  by: AdminQuery['sort_by']
  children: string
}) {
  const active = query.sort_by === by
  const dir = active && query.sort_dir === 'asc' ? 'desc' : 'asc'
  return (
    <Link
      to={adminLink(group.key, query, { sort_by: by, sort_dir: dir })}
      aria-sort={active ? (query.sort_dir === 'asc' ? 'ascending' : 'descending') : undefined}
      className="inline-flex items-center gap-1 font-semibold hover:text-action"
    >
      {children}
      {active && <Icon name="chevronDown" className={clsx('size-5', query.sort_dir === 'asc' && 'rotate-180')} />}
    </Link>
  )
}

export function StationTable({ group, query, rows, busyId, onEdit, onToggleStatus, onDelete }: Props) {
  const amountLabel = group.kind === 'swap' ? 'Pin sẵn sàng' : 'Cổng trống'
  return (
    <table className="w-full border-collapse text-left">
      <thead className="border-b border-line text-sm text-muted">
        <tr>
          <th scope="col" className="px-3 py-2">
            <SortLink group={group} query={query} by="name">
              Tên trạm
            </SortLink>
          </th>
          <th scope="col" className="px-3 py-2">Trạng thái</th>
          <th scope="col" className="px-3 py-2">Địa chỉ</th>
          <th scope="col" className="px-3 py-2 text-right">
            <SortLink group={group} query={query} by="free">
              {amountLabel}
            </SortLink>
          </th>
          <th scope="col" className="px-3 py-2 text-right">Thao tác</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((station) => {
          const busy = busyId === station.id
          const open = station.status === 'operational'
          return (
            <tr key={station.id} className="border-b border-line last:border-0 hover:bg-hover">
              <td className="px-3 py-2">
                <Link
                  to={adminLink(group.key, query, { station: station.id })}
                  className="font-semibold text-action underline-offset-2 hover:underline"
                >
                  {station.name?.trim() || 'Chưa có tên'}
                </Link>
              </td>
              <td className="px-3 py-2">
                <span className={clsx('inline-block rounded-3xl px-2.5 py-0.5 text-sm font-semibold', statusTone[station.status])}>
                  {statusLabel[station.status]}
                </span>
              </td>
              <td className="px-3 py-2 text-sm text-ink-soft">{station.address ?? '—'}</td>
              <td className="px-3 py-2 text-right tabular-nums">{formatNumber(station.free)}</td>
              <td className="px-3 py-2">
                <div className="flex justify-end gap-1">
                  <Button tone="ghost" disabled={busy} onClick={() => onEdit(station)}>
                    Sửa
                  </Button>
                  <Button tone="ghost" disabled={busy} onClick={() => onToggleStatus(station)}>
                    {open ? 'Đóng' : 'Mở'}
                  </Button>
                  <Button tone="ghost" disabled={busy} onClick={() => onDelete(station)} className="text-danger">
                    Xóa
                  </Button>
                </div>
              </td>
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}
