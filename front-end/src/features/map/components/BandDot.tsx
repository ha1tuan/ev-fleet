import clsx from 'clsx'
import type { BatteryBand } from '@/features/vehicles'

const tone: Record<BatteryBand, string> = { low: 'bg-battery-low', mid: 'bg-battery-mid', ok: 'bg-battery-ok' }

export function BandDot({ band }: { band: BatteryBand }) {
  return <i className={clsx('size-2.5 shrink-0 rounded-full', tone[band])} />
}
