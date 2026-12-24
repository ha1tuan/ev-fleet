import clsx from 'clsx'
import { Link } from 'react-router'
import { batteryBand, batteryBands, type BatteryBand, type Vehicle } from '@/features/vehicles'

const border: Record<BatteryBand, string> = {
  low: 'border-battery-low',
  mid: 'border-battery-mid',
  ok: 'border-battery-ok',
}

/** Độ rộng ba cột khớp với trục của viên pin: 20%, 20%, 60%. */
export function BatteryBands({ vehicles }: { vehicles: Vehicle[] }) {
  return (
    <div className="mt-2 grid gap-2 md:mr-3.5 md:ml-0.5 md:grid-cols-[1fr_1fr_3fr] md:gap-0.5">
      {batteryBands.map((band) => (
        <Link
          key={band.key}
          to={`/map?tab=vehicles&band=${band.key}`}
          className={clsx(
            'grid grid-cols-[5.25rem_1fr] items-center rounded-r-lg border-l-4 px-3 py-1.5 hover:bg-hover',
            'md:block md:rounded-t-none md:rounded-b-lg md:border-t-4 md:border-l-0 md:py-2.5',
            border[band.key],
          )}
        >
          <strong className="text-xl font-bold text-ink">
            {vehicles.filter((v) => batteryBand(v.battery_pct) === band.key).length} xe
          </strong>
          <span>
            <span className="block">{band.label}</span>
            <span className="block">{band.hint}</span>
          </span>
        </Link>
      ))}
    </div>
  )
}
