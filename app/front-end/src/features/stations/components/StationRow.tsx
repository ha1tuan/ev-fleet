import clsx from 'clsx'
import { Link } from 'react-router'
import { availability, stationName } from '../model/stationText'
import type { StationListItem, StationRef } from '../model/types'

const tone = { normal: 'text-ink-soft', danger: 'text-danger', inactive: 'text-inactive' }

type Props = {
  /** Chưa biết số chỗ trống thì chỉ hiện tên. */
  station: StationRef & Partial<Pick<StationListItem, 'status' | 'free'>>
  to: string
  note: string
}

export function StationRow({ station, to, note }: Props) {
  const { kind, status, free } = station
  const left = status !== undefined && free !== undefined ? availability({ kind, status, free }) : undefined
  return (
    <Link
      to={to}
      className="grid grid-cols-[minmax(0,1fr)_auto] items-start gap-x-3 gap-y-0.5 rounded-lg px-3 py-2.5 hover:bg-hover"
    >
      <span className="font-semibold wrap-break-word text-ink">{stationName(station)}</span>
      {left && <span className={clsx('text-right font-semibold', tone[left.tone])}>{left.text}</span>}
      <span className="col-span-full text-xs/4.5">{note}</span>
    </Link>
  )
}
