import clsx from 'clsx'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { batteryBand, batteryFill, LOW_PCT, MID_PCT, type Vehicle } from '@/features/vehicles'
import { useElementWidth } from '@/shared/lib/useElementWidth'
import { layoutPack } from '../model/packLayout'

const TIP_WIDTH = 196
const TIP_HEIGHT = 28
const ticks = [0, LOW_PCT, MID_PCT, 60, 80, 100]

type Props = { shown: Vehicle[]; all: Vehicle[] }

/** Cả đội xe là một viên pin, mỗi ô là một xe. Đường dùng bàn phím là ba link mức pin bên dưới. */
export function FleetPack({ shown, all }: Props) {
  const [ref, width] = useElementWidth<HTMLDivElement>()
  const [hoveredId, setHoveredId] = useState<string>()
  const navigate = useNavigate()
  const pack = layoutPack(shown, all, width)
  const hovered = pack.cells.find((cell) => cell.vehicle.id === hoveredId)
  const low = shown.filter((v) => batteryBand(v.battery_pct) === 'low').length

  return (
    <div ref={ref} className="min-h-40">
      {width > 0 && (
        <svg
          width={width}
          height={pack.height + 26}
          role="img"
          aria-label={`Phân bố mức pin của ${shown.length} xe, ${low} xe dưới ${LOW_PCT}%`}
          onPointerLeave={() => setHoveredId(undefined)}
        >
          <rect
            x="1"
            y="1"
            width={pack.inner + 2}
            height={pack.height}
            rx="12"
            className="fill-canvas stroke-ink-soft"
            strokeWidth="2"
          />
          <rect x={pack.inner + 5} y={pack.height / 2 - 20} width="6" height="40" rx="3" className="fill-ink-soft" />
          {[LOW_PCT, MID_PCT].map((pct) => (
            <line
              key={pct}
              x1={pack.at(pct)}
              x2={pack.at(pct)}
              y1="1"
              y2={pack.height + 1}
              className="stroke-muted"
              strokeDasharray="3 4"
            />
          ))}
          {pack.cells.map(({ vehicle, x, y }) => (
            <rect
              key={vehicle.id}
              x={x}
              y={y}
              width={pack.cellWidth}
              height={pack.cellHeight}
              rx="2"
              className={clsx('cursor-pointer', batteryFill[batteryBand(vehicle.battery_pct)])}
              onPointerEnter={() => setHoveredId(vehicle.id)}
              onClick={() => navigate(`/map?tab=vehicles&vehicle=${vehicle.id}`)}
            />
          ))}
          {ticks.map((pct) => (
            <text
              key={pct}
              x={pack.at(pct)}
              y={pack.height + 20}
              textAnchor={pct === 0 ? 'start' : pct === 100 ? 'end' : 'middle'}
              className="fill-muted text-xs"
            >
              {pct}%
            </text>
          ))}
          {hovered && (
            <g className="pointer-events-none">
              <rect
                x={hovered.x}
                y={hovered.y}
                width={pack.cellWidth}
                height={pack.cellHeight}
                rx="2"
                className="fill-transparent stroke-ink"
                strokeWidth="2"
              />
              <g
                transform={`translate(${Math.max(2, Math.min(width - TIP_WIDTH - 2, hovered.x + (pack.cellWidth - TIP_WIDTH) / 2))} ${Math.max(2, hovered.y - TIP_HEIGHT - 6)})`}
              >
                <rect width={TIP_WIDTH} height={TIP_HEIGHT} rx="6" className="fill-ink" />
                <text x={TIP_WIDTH / 2} y="18" textAnchor="middle" className="fill-white text-[0.8125rem] font-medium">
                  {hovered.vehicle.plate}, pin {hovered.vehicle.battery_pct}%
                </text>
              </g>
            </g>
          )}
        </svg>
      )}
    </div>
  )
}
