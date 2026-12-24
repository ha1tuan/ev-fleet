import clsx from 'clsx'
import { Link, useNavigate } from 'react-router'
import { countUnits, kindLabel, StationRow, UnitLegend, type Station } from '@/features/stations'
import { activityLabel, batteryBands, VehicleRow, type Vehicle } from '@/features/vehicles'
import { formatNumber } from '@/shared/lib/format'
import { Icon } from '@/shared/ui/Icon'
import { mapLink, matches, type MapQuery } from '../model/mapQuery'
import { BandDot } from './BandDot'

const VEHICLE_LIMIT = 60

type Props = {
  query: MapQuery
  stations: Station[]
  vehicleCount: number
  /** Xe đã lọc theo mức pin và biển số. */
  vehicles: Vehicle[]
}

const tabClass = (active: boolean) =>
  clsx(
    'rounded-3xl border px-3.5 py-1.5 font-semibold',
    active ? 'border-action bg-action text-white' : 'border-line-strong hover:bg-hover',
  )

export function BrowsePanel({ query, stations, vehicleCount, vehicles }: Props) {
  const navigate = useNavigate()
  const byVehicle = query.tab === 'vehicles'
  const placeholder = byVehicle ? 'Tìm biển số' : 'Tìm trạm'
  const foundStations = stations
    .filter((s) => matches(s.name, query.q))
    .sort((a, b) => countUnits(a, 'free') - countUnits(b, 'free'))
  const lowestFirst = [...vehicles].sort((a, b) => a.battery_pct - b.battery_pct)
  const empty = byVehicle ? vehicles.length === 0 : foundStations.length === 0

  return (
    <>
      <div className="border-b border-line px-4 pt-4 pb-3">
        <label className="flex h-11 items-center gap-2 rounded-lg border border-line-strong px-3 focus-within:border-action focus-within:ring-1 focus-within:ring-action">
          <Icon name="search" />
          <input
            type="search"
            value={query.q ?? ''}
            onChange={(e) => navigate(mapLink(query, { q: e.target.value }), { replace: true })}
            placeholder={placeholder}
            aria-label={placeholder}
            className="min-w-0 flex-1 text-ink outline-none placeholder:text-muted"
          />
        </label>
        <div className="my-3 flex gap-2">
          <Link to="/map" aria-current={byVehicle ? undefined : 'true'} className={tabClass(!byVehicle)}>
            Trạm {stations.length}
          </Link>
          <Link to="/map?tab=vehicles" aria-current={byVehicle ? 'true' : undefined} className={tabClass(byVehicle)}>
            Xe {formatNumber(vehicleCount)}
          </Link>
        </div>
        {byVehicle ? (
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
        ) : (
          <UnitLegend />
        )}
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto px-1 py-2">
        {empty && <p className="p-3">Không có kết quả khớp. Xóa bớt chữ trong ô tìm hoặc bỏ bộ lọc.</p>}
        <ul>
          {byVehicle
            ? lowestFirst.slice(0, VEHICLE_LIMIT).map((v) => (
                <li key={v.id}>
                  <VehicleRow vehicle={v} to={mapLink(query, { vehicle: v.id })} note={activityLabel[v.activity]} />
                </li>
              ))
            : foundStations.map((s) => (
                <li key={s.id}>
                  <StationRow station={s} to={mapLink(query, { station: s.id })} note={kindLabel[s.kind]} />
                </li>
              ))}
        </ul>
        {byVehicle && vehicles.length > VEHICLE_LIMIT && (
          <p className="p-3 text-xs/4.5">
            Đang hiện {VEHICLE_LIMIT} xe ít pin nhất trong {formatNumber(vehicles.length)} xe
          </p>
        )}
      </div>
    </>
  )
}
