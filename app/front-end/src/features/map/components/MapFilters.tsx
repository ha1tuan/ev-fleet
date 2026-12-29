import clsx from 'clsx'
import { Link } from 'react-router'
import type { LayerVisibility } from '../model/fleetLayers'
import { pinBands, slotFilters } from '../model/mapFilters'
import { mapLink, type MapQuery } from '../model/mapQuery'

type Props = { query: MapQuery; layers: LayerVisibility }

const chipClass = (active: boolean) =>
  clsx(
    'rounded-3xl border px-3 py-1 text-sm font-semibold',
    active ? 'border-action bg-tint text-action' : 'border-line-strong text-muted hover:bg-hover',
  )

/** Bộ lọc nổi trên bản đồ. Chỉ hiện nhóm của lớp đang bật; chọn lại chính nó là bỏ lọc. */
export function MapFilters({ query, layers }: Props) {
  if (!layers.stations && !layers.vehicles) return null
  return (
    <div className="absolute top-2 left-2 grid gap-2 rounded-2xl bg-white p-3 shadow-float md:top-4 md:left-4">
      {layers.stations && (
        <div role="group" aria-label="Chỗ trống của trạm" className="grid gap-1.5">
          <p className="text-xs/4.5 font-semibold text-ink-soft">Trạm · số chỗ trống là số mô phỏng</p>
          <div className="flex flex-wrap items-center gap-1.5">
            {slotFilters.map((slot) => {
              const active = query.slots === slot.key
              return (
                <Link
                  key={slot.key}
                  to={mapLink(query, { slots: active ? undefined : slot.key })}
                  replace
                  aria-pressed={active}
                  className={chipClass(active)}
                >
                  {slot.label}
                </Link>
              )
            })}
          </div>
          {query.slots && (
            // Cụm do backend gom sẵn, không mang số chỗ trống nên phải ẩn khi lọc.
            <p className="max-w-56 text-xs/4.5 text-muted">Đang lọc nên ẩn cụm, phóng to để thấy từng trạm.</p>
          )}
        </div>
      )}
      {layers.vehicles && (
        <div role="group" aria-label="Lọc theo mức pin của xe" className="grid gap-1.5">
          <p className="text-xs/4.5 font-semibold text-ink-soft">Lọc theo mức pin</p>
          <div className="flex flex-wrap items-center gap-1.5">
            {pinBands.map((band) => {
              const active = query.pin === band.key
              return (
                <Link
                  key={band.key}
                  to={mapLink(query, { pin: active ? undefined : band.key })}
                  replace
                  aria-pressed={active}
                  className={chipClass(active)}
                >
                  {band.label}
                </Link>
              )
            })}
          </div>
        </div>
      )}
    </div>
  )
}
