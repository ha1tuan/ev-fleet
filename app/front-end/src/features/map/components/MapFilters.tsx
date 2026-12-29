import clsx from 'clsx'
import { useState } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/shared/ui/Icon'
import type { LayerVisibility } from '../model/fleetLayers'
import { pinBands, slotFilters } from '../model/mapFilters'
import { mapLink, type MapQuery } from '../model/mapQuery'

type Props = { query: MapQuery; layers: LayerVisibility }

/** Nền xuyên thấu để vẫn thấy bản đồ phía dưới, nhưng chữ vẫn đọc được nhờ làm mờ nền. */
const cardClass = 'absolute top-2 left-2 rounded-2xl bg-white/80 shadow-float backdrop-blur-sm md:top-4 md:left-4'

const chipClass = (active: boolean) =>
  clsx(
    'rounded-3xl border px-3 py-1 text-sm font-semibold',
    active ? 'border-action bg-tint text-action' : 'border-line-strong bg-white/60 text-muted hover:bg-hover',
  )

const PANEL_ID = 'map-filters-panel'

/** Bộ lọc nổi trên bản đồ, ẩn hiện được. Chỉ hiện nhóm của lớp đang bật; chọn lại chính nó là bỏ lọc. */
export function MapFilters({ query, layers }: Props) {
  const [open, setOpen] = useState(true)
  if (!layers.stations && !layers.vehicles) return null

  const filtering = Boolean(query.slots || query.pin)

  if (!open)
    return (
      <button
        type="button"
        aria-expanded={false}
        aria-controls={PANEL_ID}
        onClick={() => setOpen(true)}
        className={clsx(cardClass, 'inline-flex h-10 items-center gap-2 px-3 font-semibold text-ink-soft hover:bg-white')}
      >
        <Icon name="sliders" />
        Hiện bộ lọc
        {/* Đang lọc mà khung đóng thì dễ tưởng bản đồ thiếu dữ liệu, nên phải báo. */}
        {filtering && <span className="size-2 rounded-full bg-action" aria-label="đang lọc" role="img" />}
      </button>
    )

  return (
    <div id={PANEL_ID} className={clsx(cardClass, 'grid gap-2 p-3')}>
      <div className="flex items-center gap-2">
        <p className="flex-1 text-sm font-semibold text-ink">Bộ lọc</p>
        <button
          type="button"
          aria-expanded
          aria-controls={PANEL_ID}
          onClick={() => setOpen(false)}
          className="grid size-7 place-items-center rounded-lg text-muted hover:bg-hover hover:text-ink"
        >
          <Icon name="close" />
          <span className="sr-only">Ẩn bộ lọc</span>
        </button>
      </div>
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
