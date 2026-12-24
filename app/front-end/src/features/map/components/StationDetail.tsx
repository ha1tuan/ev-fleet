import type { ProposalView } from '@/features/proposals'
import { countUnits, kindLabel, stationNote, UnitCells, unitLabel, type Station, type UnitStatus } from '@/features/stations'
import { MID_PCT, VehicleRow, type Vehicle } from '@/features/vehicles'
import { formatDistance } from '@/shared/lib/format'
import { distanceMeters } from '@/shared/lib/geo'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { DetailFact, DetailPanel, DetailSection } from './DetailPanel'
import { RelatedProposals } from './RelatedProposals'

const statuses: UnitStatus[] = ['charging', 'reserved', 'free', 'fault']
const NEAR_LIMIT = 4

type Props = { station: Station; vehicles: Vehicle[]; views: ProposalView[]; query: MapQuery }

export function StationDetail({ station, vehicles, views, query }: Props) {
  const near = vehicles
    .filter((v) => v.battery_pct < MID_PCT)
    .map((vehicle) => ({ vehicle, distance: distanceMeters(vehicle, station) }))
    .sort((a, b) => a.distance - b.distance)
    .slice(0, NEAR_LIMIT)
  return (
    <DetailPanel query={query}>
      <h2 className="text-lg font-bold">{station.name}</h2>
      <p className="mt-1.5 mb-4">
        {kindLabel[station.kind]}, {stationNote(station).toLowerCase()}
      </p>
      <UnitCells units={station.units.map((u) => u.status)} large />
      <dl className="mt-2">
        {statuses
          .filter((status) => countUnits(station, status) > 0)
          .map((status) => (
            <DetailFact
              key={status}
              label={
                <>
                  <UnitCells units={[status]} />
                  {unitLabel[station.kind][status]}
                </>
              }
            >
              {countUnits(station, status)}
            </DetailFact>
          ))}
      </dl>
      <RelatedProposals
        views={views.filter((v) => v.to.id === station.id || v.from?.id === station.id)}
        query={query}
      />
      {near.length > 0 && (
        <DetailSection title={`Xe gần nhất dưới ${MID_PCT}% pin`}>
          <ul className="-mx-3">
            {near.map(({ vehicle, distance }) => (
              <li key={vehicle.id}>
                <VehicleRow
                  vehicle={vehicle}
                  to={mapLink(query, { vehicle: vehicle.id })}
                  note={`Cách ${formatDistance(distance)}`}
                />
              </li>
            ))}
          </ul>
        </DetailSection>
      )}
    </DetailPanel>
  )
}
