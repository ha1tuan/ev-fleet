import { Link } from 'react-router'
import { kindLabel, nextSlot, SimulatedNote, slotStart, StationRow, type StationPage } from '@/features/stations'
import type { Result } from '@/shared/api/result'
import { formatNumber } from '@/shared/lib/format'
import { useResult } from '@/shared/lib/useResult'
import { LoadError } from '@/shared/ui/LoadError'
import { listBusyStations } from '../model/loader'

export function BusyStations({ initial }: { initial: Promise<Result<StationPage>> }) {
  const { data, loadedAt, error, loading, retry } = useResult('busy', initial, listBusyStations, nextSlot)
  const slot = loadedAt === undefined ? undefined : slotStart(loadedAt)
  return (
    <>
      {error && <LoadError error={error} retry={retry} loading={loading} staleAt={slot} className="mb-3" />}
      {!data && loading && <p role="status">Đang tải trạm</p>}
      {data?.items.length === 0 && <p>Chưa có trạm nào.</p>}
      {data && data.items.length > 0 && (
        <>
          <SimulatedNote at={slot} />
          <ul className="-mx-3 mt-2">
            {data.items.map((station) => (
              <li key={station.id}>
                <StationRow station={station} to={`/map?station=${station.id}`} note={kindLabel[station.kind]} />
              </li>
            ))}
          </ul>
        </>
      )}
      <Link to="/map" className="mt-2 inline-block font-semibold text-action underline">
        {data ? `Xem cả ${formatNumber(data.total)} trạm trên bản đồ` : 'Xem trạm trên bản đồ'}
      </Link>
    </>
  )
}
