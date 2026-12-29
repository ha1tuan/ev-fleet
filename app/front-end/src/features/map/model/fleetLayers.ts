import type { ExpressionSpecification, Map as MapLibreMap } from 'maplibre-gl'
import { readToken } from '@/shared/map/readToken'
import { demandFeatures, vehicleFeatures } from './geojson'

export type LayerName = 'stations' | 'vehicles' | 'demand'
export type LayerVisibility = Record<LayerName, boolean>

export const VEHICLE_LAYER = 'vehicles'
export const DEMAND_LAYER = 'demand'

/** Thêm nguồn và lớp dữ liệu, ban đầu để trống. */
export function addFleetLayers(map: MapLibreMap) {
  const bandColor: ExpressionSpecification = [
    'match', ['get', 'band'],
    'low', readToken('--color-battery-low'),
    'mid', readToken('--color-battery-mid'),
    readToken('--color-battery-ok'),
  ]
  const byBand = (low: number, other: number): ExpressionSpecification => ['match', ['get', 'band'], 'low', low, other]

  map.addSource(DEMAND_LAYER, { type: 'geojson', data: demandFeatures([]) })
  map.addLayer(
    {
      id: DEMAND_LAYER,
      type: 'fill',
      source: DEMAND_LAYER,
      paint: {
        'fill-color': [
          'match', ['get', 'level'],
          1, readToken('--color-heat-1'),
          2, readToken('--color-heat-2'),
          3, readToken('--color-heat-3'),
          4, readToken('--color-heat-4'),
          readToken('--color-heat-5'),
        ],
        'fill-opacity': 0.55,
        'fill-outline-color': readToken('--color-white'),
      },
    },
    // Nằm dưới mọi lớp chữ của style nền.
    map.getStyle().layers.find((layer) => layer.type === 'symbol')?.id,
  )
  map.addSource(VEHICLE_LAYER, { type: 'geojson', data: vehicleFeatures([]) })
  map.addLayer({
    id: VEHICLE_LAYER,
    type: 'circle',
    source: VEHICLE_LAYER,
    layout: { 'circle-sort-key': ['get', 'order'] },
    paint: {
      'circle-color': bandColor,
      'circle-radius': ['interpolate', ['linear'], ['zoom'], 10, byBand(4.5, 3), 13, byBand(7, 5), 16, 9],
      'circle-stroke-color': readToken('--color-white'),
      'circle-stroke-width': ['interpolate', ['linear'], ['zoom'], 10, 0.8, 13, 1.5],
    },
  })
}
