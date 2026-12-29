import { useMemo, useState } from 'react'
import { useLoaderData, useNavigate, useSearchParams } from 'react-router'
import type { LayerVisibility } from '../model/fleetLayers'
import { formatPoint } from '../model/latLng'
import type { loader } from '../model/loader'
import { pinBandOf } from '../model/mapFilters'
import { mapLink, readMapQuery } from '../model/mapQuery'
import type { LatLngPoint } from '../model/routeTypes'
import { useRoute } from '../model/useRoute'
import { FleetMap } from './FleetMap'
import { LayerToggle } from './LayerToggle'
import { MapFilters } from './MapFilters'
import { MapLegend } from './MapLegend'
import { RoutePanel, type PickTarget } from './RoutePanel'

/** Hằng để tham chiếu không đổi, nếu không effect của FleetMap chạy lại mỗi lần render. */
const EMPTY_POINTS: LatLngPoint[] = []

export function MapPage() {
  const { vehicles, demandCells } = useLoaderData<typeof loader>()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const [layers, setLayers] = useState<LayerVisibility>({ stations: true, vehicles: true, demand: false })
  const [picking, setPicking] = useState<PickTarget>()
  const query = useMemo(() => readMapQuery(params), [params])
  const route = useRoute(query)
  const routePoints = route.status === 'done' && route.route ? route.route.points : EMPTY_POINTS

  const shown = useMemo(
    () => (query.pin ? vehicles.filter((v) => pinBandOf(v.battery_pct) === query.pin) : vehicles),
    [vehicles, query.pin],
  )

  return (
    <div className="relative h-full min-h-120 overflow-hidden">
      <h1 className="sr-only">Bản đồ trạm và xe</h1>
      <FleetMap
        vehicles={shown}
        demandCells={demandCells}
        layers={layers}
        slots={query.slots}
        routePoints={routePoints}
        routeBounds={route.status === 'done' ? route.route?.bounds : undefined}
        onPickPoint={(point) => {
          // Chưa chọn ô nào thì bấm bản đồ chỉ để xem, không ghi gì.
          if (!picking) return
          navigate(mapLink(query, { [picking]: formatPoint(point) }), { replace: true })
          // Bỏ chọn ngay: một lần chọn ô là một lần điền, nếu không mọi cú bấm sau đó
          // đều dời điểm, kể cả bấm để xem trạm hay để mở cụm.
          setPicking(undefined)
        }}
      />
      <MapFilters query={query} layers={layers} />
      <LayerToggle layers={layers} onChange={setLayers} />
      <MapLegend layers={layers} />
      <RoutePanel query={query} state={route} picking={picking} onPicking={setPicking} />
    </div>
  )
}
