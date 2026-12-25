import type { ExpressionSpecification, Map as MapLibreMap } from 'maplibre-gl'
import { readToken } from '@/shared/map/readToken'
import { demandFeatures, lineFeatures, vehicleFeatures } from './geojson'

export type LayerName = 'stations' | 'vehicles' | 'demand'
export type LayerVisibility = Record<LayerName, boolean>

export const VEHICLE_LAYER = 'vehicles'
export const SELECTED_LAYER = 'vehicle-selected'
export const DEMAND_LAYER = 'demand'
export const LINK_SOURCE = 'proposal-link'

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
  map.addSource(LINK_SOURCE, { type: 'geojson', data: lineFeatures() })
  map.addLayer({
    id: LINK_SOURCE,
    type: 'line',
    source: LINK_SOURCE,
    layout: { 'line-cap': 'round' },
    paint: { 'line-color': readToken('--color-action'), 'line-width': 3, 'line-dasharray': [0.2, 2] },
  })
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
  map.addLayer({
    id: SELECTED_LAYER,
    type: 'circle',
    source: VEHICLE_LAYER,
    filter: ['==', ['get', 'id'], ''],
    paint: {
      'circle-color': bandColor,
      'circle-radius': 10,
      'circle-stroke-width': 4,
      'circle-stroke-color': readToken('--color-ink'),
    },
  })
}
