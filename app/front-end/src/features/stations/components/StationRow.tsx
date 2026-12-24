import clsx from 'clsx'
import { Link } from 'react-router'
import { availability } from '../model/stationText'
import type { Station } from '../model/types'
import { UnitCells } from './UnitCells'

const tone = { normal: 'text-ink-soft', danger: 'text-danger', inactive: 'text-inactive' }

type Props = { station: Station; to: string; note: string }

export function StationRow({ station, to, note }: Props) {
  const free = availability(station)
  return (
    <Link
      to={to}
      className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-3 gap-y-1.5 rounded-lg px-3 py-2.5 hover:bg-hover"
    >
      <span className="font-semibold text-ink">{station.name}</span>
      <span className={clsx('text-right font-semibold', tone[free.tone])}>{free.text}</span>
      <UnitCells units={station.units.map((unit) => unit.status)} />
      <span className="text-right text-xs/4.5">{note}</span>
    </Link>
  )
}
