import { Link } from 'react-router'
import { kindLabel, nextSlot, SimulatedNote, slotStart, StationRow, type StationListItem, type StationPage } from '@/features/stations'
import type { Result } from '@/shared/api/result'
import { formatDistance, formatNumber } from '@/shared/lib/format'
import { useResult } from '@/shared/lib/useResult'
import { buttonClass } from '@/shared/ui/Button'
import { LoadError } from '@/shared/ui/LoadError'
import { MAX_PAGES, mapLink, type MapQuery } from '../model/mapQuery'
import { listStationPages } from '../model/stationPages'

/** Tọa độ trên ô bản đồ bị làm tròn vài mét. */
const SAME_PLACE_M = 50

function rowNote(station: StationListItem, near: boolean) {
  const kind = kindLabel[station.kind]
  if (!near || station.distance_m === null) return kind
  return station.distance_m < SAME_PLACE_M
    ? `${kind}, tại vị trí đã chọn`
    : `${kind}, cách ${formatDistance(station.distance_m)}`
}

type Props = {
  query: MapQuery
  initial?: Promise<Result<StationPage>>
  /** Phần khác của khung cũng cần tải lại khi người dùng bấm "Thử lại". */
  onRetry: () => void
}

export function StationList({ query, initial, onRetry }: Props) {
  const { at, pages } = query
  const key = JSON.stringify([at, query.categories])
  const { data, loadedAt, error, loading, retry } = useResult(
    key,
    initial,
    (signal) => listStationPages(query, signal),
    nextSlot,
  )
  const retryAll = () => {
    retry()
    onRetry()
  }
  const slot = loadedAt === undefined ? undefined : slotStart(loadedAt)
  const more = data !== undefined && data.total > data.items.length

  return (
    <>
      {at && (
        <div className="flex items-center justify-between gap-3 px-3 pt-1 pb-2">
          <h2 className="font-bold">Trạm tại vị trí đã chọn</h2>
          <Link to={mapLink(query, { at: undefined })} className="shrink-0 font-semibold text-action underline">
            Bỏ chọn vị trí
          </Link>
        </div>
      )}
      {error && <LoadError error={error} retry={retryAll} loading={loading} staleAt={slot} className="px-3 pb-2" />}
      {!data && loading && (
        <p role="status" className="p-3">
          Đang tải danh sách trạm
        </p>
      )}
      {data && data.items.length === 0 && <p className="p-3">Không có trạm nào khớp. Xóa bớt chữ trong ô tìm.</p>}
      {data && data.items.length > 0 && (
        <>
          <SimulatedNote at={slot} className="px-3 pb-1" />
          <ul>
            {data.items.map((station) => (
              <li key={station.id}>
                <StationRow
                  station={station}
                  to={mapLink(query, { station: station.id })}
                  note={rowNote(station, at !== undefined)}
                />
              </li>
            ))}
          </ul>
          <div className="grid justify-items-start gap-2 p-3">
            <p className="text-xs/4.5">
              Đang hiện {formatNumber(data.items.length)} trong {formatNumber(data.total)} trạm
              {more && pages >= MAX_PAGES && '. Gõ tên để thu hẹp danh sách.'}
            </p>
            {more && pages < MAX_PAGES && (
              <Link
                to={mapLink(query, { pages: pages + 1 })}
                replace
                preventScrollReset
                className={buttonClass('secondary')}
              >
                Xem thêm
              </Link>
            )}
          </div>
        </>
      )}
    </>
  )
}
