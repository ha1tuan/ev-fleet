import type { Feature, LineString } from 'geojson'
import type { GeoJSONSource, Map as MapLibreMap } from 'maplibre-gl'
import { readToken } from '@/shared/map/readToken'
import { VEHICLE_LAYER } from './fleetLayers'
import { toLngLat } from './geojson'
import type { LatLngPoint } from './routeTypes'

export const ROUTE_LAYER = 'route'

const LINE_WIDTH = 4

/** Mảng rỗng cho LineString rỗng, dùng để xóa đường cũ khỏi bản đồ. */
export const routeLine = (points: LatLngPoint[]): Feature<LineString> => ({
  type: 'Feature',
  properties: {},
  geometry: { type: 'LineString', coordinates: points.map(toLngLat) },
})

/**
 * Nằm trên lớp nhu cầu nhưng dưới ghim xe và trạm, nếu không đường sẽ che mất ghim.
 * Gọi sau `addFleetLayers` để `VEHICLE_LAYER` đã tồn tại.
 */
export function addRouteLayer(map: MapLibreMap) {
  map.addSource(ROUTE_LAYER, { type: 'geojson', data: routeLine([]) })
  map.addLayer(
    {
      id: ROUTE_LAYER,
      type: 'line',
      source: ROUTE_LAYER,
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': readToken('--color-action'), 'line-width': LINE_WIDTH },
    },
    VEHICLE_LAYER,
  )
}

export function setRoute(map: MapLibreMap, points: LatLngPoint[]) {
  map.getSource<GeoJSONSource>(ROUTE_LAYER)?.setData(routeLine(points))
}
