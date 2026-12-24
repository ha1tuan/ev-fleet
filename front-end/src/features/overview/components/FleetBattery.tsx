import clsx from 'clsx'
import { useState } from 'react'
import { VehicleImage, vehicleTypeLabel, type Vehicle, type VehicleType } from '@/features/vehicles'
import { formatNumber } from '@/shared/lib/format'
import { BatteryBands } from './BatteryBands'
import { FleetPack } from './FleetPack'

type Filter = 'all' | VehicleType
const filters: Filter[] = ['all', 'car', 'bike']

export function FleetBattery({ vehicles }: { vehicles: Vehicle[] }) {
  const [filter, setFilter] = useState<Filter>('all')
  const byFilter = (f: Filter) => (f === 'all' ? vehicles : vehicles.filter((v) => v.type === f))
  const shown = byFilter(filter)

  return (
    <section aria-label="Mức pin của đội xe" className="mt-7">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-x-6 gap-y-3">
        <p>Mỗi ô là một xe, xếp theo mức pin</p>
        <div role="group" aria-label="Loại xe" className="flex flex-wrap gap-2">
          {filters.map((f) => (
            <button
              key={f}
              type="button"
              aria-pressed={filter === f}
              onClick={() => setFilter(f)}
              className={clsx(
                'inline-flex h-10.5 items-center gap-2 rounded-3xl border px-3.5 font-semibold',
                filter === f ? 'border-action bg-tint text-action' : 'border-line-strong hover:bg-hover',
              )}
            >
              {f !== 'all' && <VehicleImage type={f} size="sm" />}
              {f === 'all' ? 'Tất cả' : vehicleTypeLabel[f]}
              <span className="font-normal tabular-nums">{formatNumber(byFilter(f).length)}</span>
            </button>
          ))}
        </div>
      </div>
      <FleetPack shown={shown} all={vehicles} />
      <BatteryBands vehicles={shown} />
    </section>
  )
}
