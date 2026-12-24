import { Link } from 'react-router'
import { byPressure, kindLabel, StationRow, stationNote, UnitLegend, type Station } from '@/features/stations'

const LIMIT = 6

export function BusyStations({ stations }: { stations: Station[] }) {
  if (stations.length === 0) return <p>Chưa có trạm nào.</p>
  const note = (s: Station) =>
    s.kind === 'swap' ? `${kindLabel.swap}, ${stationNote(s).toLowerCase()}` : stationNote(s)
  return (
    <>
      <UnitLegend />
      <ul className="-mx-3 mt-2">
        {[...stations]
          .sort(byPressure)
          .slice(0, LIMIT)
          .map((station) => (
            <li key={station.id}>
              <StationRow station={station} to={`/map?station=${station.id}`} note={note(station)} />
            </li>
          ))}
      </ul>
      <Link to="/map" className="mt-2 inline-block font-semibold text-action underline">
        Xem cả {stations.length} trạm trên bản đồ
      </Link>
    </>
  )
}
