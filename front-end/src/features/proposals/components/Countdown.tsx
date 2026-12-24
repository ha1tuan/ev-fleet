import { formatCountdown } from '@/shared/lib/format'
import { useNow } from '@/shared/lib/useNow'

export function Countdown({ until }: { until: string }) {
  const now = useNow()
  return (
    <span className="whitespace-nowrap">
      còn <b className="font-semibold text-ink tabular-nums">{formatCountdown(Date.parse(until) - now)}</b>
    </span>
  )
}
