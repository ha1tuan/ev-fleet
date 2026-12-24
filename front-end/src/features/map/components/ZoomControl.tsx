import type { Map as MapLibreMap } from 'maplibre-gl'
import { Icon } from '@/shared/ui/Icon'

const button = 'grid size-10 place-items-center text-ink-soft hover:bg-hover focus-visible:-outline-offset-2'

export function ZoomControl({ map }: { map: MapLibreMap }) {
  return (
    <div className="absolute top-17 right-4 hidden overflow-hidden rounded-lg bg-white shadow-float md:grid">
      <button type="button" aria-label="Phóng to" className={button} onClick={() => map.zoomIn()}>
        <Icon name="plus" />
      </button>
      <button type="button" aria-label="Thu nhỏ" className={button} onClick={() => map.zoomOut()}>
        <Icon name="minus" />
      </button>
    </div>
  )
}
