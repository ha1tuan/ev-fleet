import { Link } from 'react-router'
import type { ProposalView } from '@/features/proposals'
import {
  kindLabel,
  SimulatedNote,
  stationFacts,
  stationName,
  statusLabel,
  type StationDetail as Station,
} from '@/features/stations'
import { MID_PCT, VehicleRow, type Vehicle } from '@/features/vehicles'
import { formatDistance } from '@/shared/lib/format'
import { distanceMeters } from '@/shared/lib/geo'
import type { Loadable } from '@/shared/lib/useResult'
import { LoadError } from '@/shared/ui/LoadError'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { DetailFact, DetailPanel, DetailSection } from './DetailPanel'
import { RelatedProposals } from './RelatedProposals'

const NEAR_LIMIT = 4
// Link có id gõ sai cũng là không có trạm này.
const missingCodes = new Set(['STATION_NOT_FOUND', 'INVALID_REQUEST'])

type Props = { detail: Loadable<Station>; vehicles: Vehicle[]; views: ProposalView[]; query: MapQuery }

export function StationDetail({ detail, vehicles, views, query }: Props) {
  const { data: station, error, loading, retry } = detail
  if (error && missingCodes.has(error.code)) {
    return (
      <DetailPanel query={query}>
        <h2 className="text-lg font-bold">Không tìm thấy trạm này</h2>
        <p className="mt-1.5">
          Trạm có thể đã bị xóa hoặc link bị sai.{' '}
          <Link to="/map" className="font-semibold text-action underline">
            Xem danh sách trạm
          </Link>
        </p>
      </DetailPanel>
    )
  }
  return (
    <DetailPanel query={query}>
      {error && (
        <LoadError error={error} retry={retry} loading={loading} staleAt={station?.simulated_at} className="mb-4" />
      )}
      {!station && loading && <p role="status">Đang tải trạm</p>}
      {station && <StationFacts station={station} vehicles={vehicles} views={views} query={query} />}
    </DetailPanel>
  )
}

function StationFacts({ station, vehicles, views, query }: Omit<Props, 'detail'> & { station: Station }) {
  const { equipment, live } = stationFacts(station)
  const near = vehicles
    .filter((v) => v.battery_pct < MID_PCT)
    .map((vehicle) => ({ vehicle, distance: distanceMeters(vehicle, station) }))
    .sort((a, b) => a.distance - b.distance)
    .slice(0, NEAR_LIMIT)
  return (
    <>
      <h2 className="text-lg font-bold wrap-break-word">{stationName(station)}</h2>
      <p className="mt-1.5">
        {kindLabel[station.kind]}, {statusLabel[station.status].toLocaleLowerCase('vi')}
      </p>
      <dl className="mt-3">
        {equipment.map(({ label, value }) => (
          <DetailFact key={label} label={label}>
            {value}
          </DetailFact>
        ))}
      </dl>
      {live.length > 0 && (
        <>
          <SimulatedNote at={station.simulated_at} className="mt-5" />
          <dl>
            {live.map(({ label, value }) => (
              <DetailFact key={label} label={label}>
                {value}
              </DetailFact>
            ))}
          </dl>
        </>
      )}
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
    </>
  )
}
