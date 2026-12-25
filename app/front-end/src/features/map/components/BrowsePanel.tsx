import clsx from 'clsx'
import { Link, useNavigate } from 'react-router'
import { nextSlot, type StationPage } from '@/features/stations'
import { activityLabel, batteryBands, VehicleRow, type Vehicle } from '@/features/vehicles'
import type { CategoryPage } from '@/features/categories'
import type { Result } from '@/shared/api/result'
import { formatNumber } from '@/shared/lib/format'
import { useResult } from '@/shared/lib/useResult'
import { countStations } from '../model/loader'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { BandDot } from './BandDot'
import { CategoryFilter } from './CategoryFilter'
import { SearchBox } from './SearchBox'
import { StationList } from './StationList'

const VEHICLE_LIMIT = 60
const TYPING_MS = 300

type Props = {
  query: MapQuery
  stationList?: Promise<Result<StationPage>>
  stationTotal?: Promise<Result<StationPage>>
  /** Nhãn của bộ lọc nhóm trạm, lấy từ bảng danh mục. */
  stationCategories?: Promise<Result<CategoryPage>>
  vehicleCount: number
  /** Xe đã lọc theo mức pin và biển số. */
  vehicles: Vehicle[]
}

const tabClass = (active: boolean) =>
  clsx(
    'rounded-3xl border px-3.5 py-1.5 font-semibold',
    active ? 'border-action bg-action text-white' : 'border-line-strong hover:bg-hover',
  )

export function BrowsePanel({ query, stationList, stationTotal, stationCategories, vehicleCount, vehicles }: Props) {
  const navigate = useNavigate()
  const byVehicle = query.tab === 'vehicles'
  const total = useResult('total', stationTotal, countStations, nextSlot)
  const lowestFirst = [...vehicles].sort((a, b) => a.battery_pct - b.battery_pct)

  return (
    <>
      <div className="border-b border-line px-4 pt-4 pb-3">
        <SearchBox
          key={query.tab}
          label={byVehicle ? 'Tìm biển số' : 'Tìm trạm'}
          value={query.q ?? ''}
          delayMs={byVehicle ? 0 : TYPING_MS}
          onSearch={(q) => void navigate(mapLink(query, { q: q || undefined }), { replace: true })}
        />
        <div className="my-3 flex gap-2">
          <Link to="/map" aria-current={byVehicle ? undefined : 'true'} className={tabClass(!byVehicle)}>
            Trạm {total.data && formatNumber(total.data.total)}
          </Link>
          <Link to="/map?tab=vehicles" aria-current={byVehicle ? 'true' : undefined} className={tabClass(byVehicle)}>
            Xe {formatNumber(vehicleCount)}
          </Link>
        </div>
        {!byVehicle && <CategoryFilter query={query} categories={stationCategories} />}
        {byVehicle && (
          <div className="flex flex-wrap gap-1.5">
            {batteryBands.map((band) => {
              const active = query.band === band.key
              return (
                <Link
                  key={band.key}
                  to={mapLink(query, { band: active ? undefined : band.key })}
                  aria-current={active ? 'true' : undefined}
                  className={clsx(
                    'inline-flex items-center gap-1.5 rounded-lg px-2 py-1 text-xs/4.5',
                    active ? 'bg-tint font-semibold text-action' : 'bg-hover font-medium text-ink-soft',
                  )}
                >
                  <BandDot band={band.key} />
                  {band.label}
                </Link>
              )
            })}
          </div>
        )}
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto px-1 py-2">
        {!byVehicle && <StationList query={query} initial={stationList} onRetry={total.retry} />}
        {byVehicle && vehicles.length === 0 && (
          <p className="p-3">Không có kết quả khớp. Xóa bớt chữ trong ô tìm hoặc bỏ bộ lọc.</p>
        )}
        {byVehicle && (
          <ul>
            {lowestFirst.slice(0, VEHICLE_LIMIT).map((v) => (
              <li key={v.id}>
                <VehicleRow vehicle={v} to={mapLink(query, { vehicle: v.id })} note={activityLabel[v.activity]} />
              </li>
            ))}
          </ul>
        )}
        {byVehicle && vehicles.length > VEHICLE_LIMIT && (
          <p className="p-3 text-xs/4.5">
            Đang hiện {VEHICLE_LIMIT} xe ít pin nhất trong {formatNumber(vehicles.length)} xe
          </p>
        )}
      </div>
    </>
  )
}
