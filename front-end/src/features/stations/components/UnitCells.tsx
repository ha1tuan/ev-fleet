import type { UnitStatus } from '../model/types'

const WIDTH = 12
const HEIGHT = 16
const GAP = 3

const tone: Record<UnitStatus, string> = {
  charging: 'fill-action stroke-action',
  reserved: 'fill-reserved stroke-reserved',
  free: 'fill-white stroke-primary',
  fault: 'fill-hover stroke-muted',
}

type Props = { units: UnitStatus[]; large?: boolean }

/** Mỗi ô là một trụ sạc hoặc một ngăn pin. Con số tương ứng luôn được viết bằng chữ ở cạnh. */
export function UnitCells({ units, large = false }: Props) {
  const width = units.length * (WIDTH + GAP) - GAP
  const scale = large ? 1.35 : 1
  return (
    <svg
      width={width * scale}
      height={HEIGHT * scale}
      viewBox={`0 0 ${width} ${HEIGHT}`}
      className="max-w-full shrink-0"
      strokeWidth="1.5"
      aria-hidden="true"
    >
      {units.map((status, index) => {
        const x = index * (WIDTH + GAP)
        return (
          <g key={index}>
            <rect x={x + 0.75} y=".75" width={WIDTH - 1.5} height={HEIGHT - 1.5} rx="2.5" className={tone[status]} />
            {status === 'fault' && (
              <path d={`M${x + 3.5} 5.5l5 5m0-5l-5 5`} className="stroke-muted" strokeLinecap="round" />
            )}
          </g>
        )
      })}
    </svg>
  )
}
