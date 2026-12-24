import type { ProposalView } from '@/features/proposals'
import { countUnits, StationRow, type Station } from '@/features/stations'
import { activityLabel, BatteryLevel, VehicleImage, type Vehicle } from '@/features/vehicles'
import { formatDistance, formatRange } from '@/shared/lib/format'
import { distanceMeters } from '@/shared/lib/geo'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { DetailFact, DetailPanel, DetailSection } from './DetailPanel'
import { RelatedProposals } from './RelatedProposals'

const NEAR_LIMIT = 3

type Props = { vehicle: Vehicle; stations: Station[]; views: ProposalView[]; query: MapQuery }

export function VehicleDetail({ vehicle, stations, views, query }: Props) {
  // Xe máy đổi pin ở tủ, ô tô sạc ở trụ.
  const kind = vehicle.type === 'bike' ? 'swap' : 'charge'
  const near = stations
    .filter((s) => s.kind === kind && s.status !== 'offline' && countUnits(s, 'free') > 0)
    .map((station) => ({ station, distance: distanceMeters(vehicle, station) }))
    .sort((a, b) => a.distance - b.distance)
    .slice(0, NEAR_LIMIT)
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
        {near.length === 0 && <p>Mọi trạm phù hợp đều đã hết chỗ.</p>}
        <ul className="-mx-3">
          {near.map(({ station, distance }) => (
            <li key={station.id}>
              <StationRow
                station={station}
                to={mapLink(query, { station: station.id })}
                note={`Cách ${formatDistance(distance)}`}
              />
            </li>
          ))}
        </ul>
      </DetailSection>
    </DetailPanel>
  )
}
