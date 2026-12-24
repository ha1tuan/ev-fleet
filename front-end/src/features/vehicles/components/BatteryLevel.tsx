import { batteryBand, batteryFill } from '../model/battery'

const FULL_WIDTH = 21

export function BatteryLevel({ pct }: { pct: number }) {
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap text-ink-soft tabular-nums">
      <svg width="30" height="14" viewBox="0 0 30 14" aria-hidden="true">
        <rect x=".75" y=".75" width="25.5" height="12.5" rx="3" className="fill-none stroke-current" strokeWidth="1.5" />
        <rect x="27.6" y="4.5" width="2" height="5" rx="1" className="fill-current" />
        <rect x="3" y="3" width={(FULL_WIDTH * pct) / 100} height="8" rx="1.2" className={batteryFill[batteryBand(pct)]} />
      </svg>
      <span className="sr-only">Pin</span>
      <b className="font-semibold">{pct}%</b>
    </span>
  )
}
