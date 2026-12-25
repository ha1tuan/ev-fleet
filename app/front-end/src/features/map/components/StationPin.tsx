import clsx from 'clsx'
import { Link } from 'react-router'
import { stationName, type StationRef, type StationTone } from '@/features/stations'
import { Icon } from '@/shared/ui/Icon'
import styles from './StationPin.module.scss'

/** Ghim không có `text` là trạm chưa biết số chỗ trống. */
export type PinnedStation = { station: StationRef; tone: StationTone; text?: string }

const look = { normal: styles.open, danger: styles.full, inactive: styles.offline }

export function StationPin({ station, tone, text, to }: PinnedStation & { to: string }) {
  const name = stationName(station)
  return (
    <Link
      to={to}
      title={name}
      aria-label={text ? `${name}, ${text}` : name}
      className={clsx(styles.pin, look[tone], styles.selected)}
    >
      <Icon name={station.kind === 'swap' ? 'battery' : 'station'} className="size-4.5" />
      {text}
    </Link>
  )
}
