import type { ProposalView } from '@/features/proposals'
import { listStations, nextSlot, SimulatedNote, slotStart, StationRow, type StationPage } from '@/features/stations'
import { activityLabel, BatteryLevel, VehicleImage, type Vehicle } from '@/features/vehicles'
import type { Result } from '@/shared/api/result'
import { formatDistance, formatRange } from '@/shared/lib/format'
import { useResult } from '@/shared/lib/useResult'
import { LoadError } from '@/shared/ui/LoadError'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { nearbyQuery } from '../model/selection'
import { DetailFact, DetailPanel, DetailSection } from './DetailPanel'
import { RelatedProposals } from './RelatedProposals'

type Props = {
  vehicle: Vehicle
  nearbyStations?: Promise<Result<StationPage>>
  views: ProposalView[]
  query: MapQuery
}

export function VehicleDetail({ vehicle, nearbyStations, views, query }: Props) {
  const near = useResult(
    vehicle.id,
    nearbyStations,
    (signal) => listStations(nearbyQuery(vehicle), signal),
    nextSlot,
  )
  const slot = near.loadedAt === undefined ? undefined : slotStart(near.loadedAt)
  return (
    <DetailPanel query={query}>
      <div className="mb-3 flex items-center gap-4">
        <VehicleImage type={vehicle.type} size="lg" />
        <div>
          <h2 className="text-lg font-bold">{vehicle.plate}</h2>
          <p>{activityLabel[vehicle.activity]}</p>
        </div>
      </div>
      <dl>
        <DetailFact label="Mức pin">
          <BatteryLevel pct={vehicle.battery_pct} />
        </DetailFact>
        <DetailFact label="Còn đi được">khoảng {formatRange(vehicle.range_m)}</DetailFact>
      </dl>
      <RelatedProposals views={views.filter((v) => v.vehicle?.id === vehicle.id)} query={query} />
      <DetailSection title="Trạm gần nhất còn chỗ">
        {near.error && <LoadError error={near.error} retry={near.retry} loading={near.loading} staleAt={slot} />}
        {!near.data && near.loading && <p role="status">Đang tìm trạm</p>}
        {near.data?.items.length === 0 && <p>Mọi trạm phù hợp đều đã hết chỗ.</p>}
        {near.data && near.data.items.length > 0 && (
          <>
            <SimulatedNote at={slot} />
            <ul className="-mx-3">
              {near.data.items.map((station) => (
                <li key={station.id}>
                  <StationRow
                    station={station}
                    to={mapLink(query, { station: station.id })}
                    note={`Cách ${formatDistance(station.distance_m ?? 0)}`}
                  />
                </li>
              ))}
            </ul>
          </>
        )}
      </DetailSection>
    </DetailPanel>
  )
}
