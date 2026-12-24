import { formatHour } from '@/shared/lib/format'
import { useElementWidth } from '@/shared/lib/useElementWidth'
import { demandSummary } from '../model/summary'
import type { DemandForecast } from '../model/types'

const HEIGHT = 150
const TOP = 6
const MAX_BAR = 36

export function DemandChart({ forecast }: { forecast: DemandForecast }) {
  const [ref, width] = useElementWidth<HTMLDivElement>()
  const { capacity, hours } = forecast
  const max = Math.max(capacity, ...hours.map((h) => h.units_needed))
  const y = (units: number) => TOP + (HEIGHT - TOP) * (1 - units / max)
  const step = width / Math.max(1, hours.length)
  const bar = Math.min(MAX_BAR, step * 0.55)

  return (
    <div>
      <p className="mb-3.5">{demandSummary(forecast)}</p>
      <div ref={ref} className="h-44">
        {width > 0 && hours.length > 0 && (
          <svg
            width={width}
            height={HEIGHT + 26}
            role="img"
            aria-label={`Số trụ cần theo giờ: ${hours.map((h) => `${formatHour(h.starts_at)} ${h.units_needed}`).join(', ')}`}
          >
            {hours.map((hour, index) => {
              const x = index * step + (step - bar) / 2
              const middle = index * step + step / 2
              const met = Math.min(hour.units_needed, capacity)
              const short = hour.units_needed - met
              return (
                <g key={hour.starts_at} textAnchor="middle" className="text-xs">
                  <title>{`${formatHour(hour.starts_at)}: cần ${hour.units_needed} trụ${short ? `, thiếu ${short}` : ''}`}</title>
                  <rect x={index * step} width={step} height={HEIGHT} className="fill-transparent" />
                  <rect x={x} y={y(met)} width={bar} height={HEIGHT - y(met)} className="fill-primary" />
                  {short > 0 && (
                    <rect
                      x={x}
                      y={y(hour.units_needed)}
                      width={bar}
                      height={Math.max(1, y(capacity) - y(hour.units_needed) - 2)}
                      className="fill-battery-low"
                    />
                  )}
                  <text x={middle} y={HEIGHT - 8} className="fill-ink font-semibold">
                    {hour.units_needed}
                  </text>
                  <text x={middle} y={HEIGHT + 18} className="fill-muted">
                    {formatHour(hour.starts_at)}
                  </text>
                </g>
              )
            })}
            <line x2={width} y1={y(capacity) - 1} y2={y(capacity) - 1} className="stroke-ink" strokeWidth="2" />
            <line x2={width} y1={HEIGHT} y2={HEIGHT} className="stroke-line-strong" />
          </svg>
        )}
      </div>
      <ul className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs/4.5">
        <li className="inline-flex items-center gap-1.5">
          <i className="size-3 rounded-xs bg-primary" />
          Đáp ứng được
        </li>
        <li className="inline-flex items-center gap-1.5">
          <i className="size-3 rounded-xs bg-battery-low" />
          Phần thiếu
        </li>
        <li className="inline-flex items-center gap-1.5">
          <i className="h-0.5 w-3 bg-ink" />
          {capacity} trụ đang chạy
        </li>
      </ul>
    </div>
  )
}
