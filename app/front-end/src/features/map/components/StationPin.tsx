import clsx from 'clsx'
import { Link } from 'react-router'
import { availability, countUnits, type Station } from '@/features/stations'
import { Icon } from '@/shared/ui/Icon'
import styles from './StationPin.module.scss'

type Props = { station: Station; to: string; selected: boolean; dimmed: boolean }

const look = { normal: styles.open, danger: styles.full, inactive: styles.offline }

export function StationPin({ station, to, selected, dimmed }: Props) {
  const free = availability(station)
  return (
    <Link
      to={to}
      title={station.name}
      aria-label={`${station.name}, ${free.text.toLowerCase()}`}
      className={clsx(styles.pin, look[free.tone], selected && styles.selected, dimmed && styles.dimmed)}
    >
      <Icon name={station.kind === 'swap' ? 'battery' : 'station'} className="size-4.5" />
      {station.status === 'offline' ? 'Ngừng' : countUnits(station, 'free')}
    </Link>
  )
}
