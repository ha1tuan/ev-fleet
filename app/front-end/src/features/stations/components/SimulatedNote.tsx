import { formatClock } from '@/shared/lib/format'

/** Bắt buộc đặt ở mọi chỗ hiện số đang sạc hoặc còn trống, tới khi có nguồn số liệu thật. */
export function SimulatedNote({ at, className }: { at?: string; className?: string }) {
  return (
    <p className={className}>
      <span className="rounded bg-hover px-1.5 py-0.5 text-xs/4.5 font-medium text-ink-soft">
        Số mô phỏng{at && `, lúc ${formatClock(at)}`}
      </span>
    </p>
  )
}
