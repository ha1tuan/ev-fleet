import type { ExpressionSpecification, FilterSpecification, Map as MapLibreMap, VectorTileSource } from 'maplibre-gl'
import {
  categoryParam,
  stationTilesUrl,
  statusLabel,
  type StationCategory,
  type StationKind,
  type StationTone,
} from '@/features/stations'
import type { LatLng } from '@/shared/lib/geo'
import { readToken } from '@/shared/map/readToken'
import { SELECTED_LAYER } from './fleetLayers'
import { addPinImages, PIN_TEXT_SHIFT_PX, pinImage } from './pinImages'

const SOURCE = 'stations'
export const CLUSTER_LAYER = 'station-clusters'
export const CLUSTER_COUNT_LAYER = 'station-cluster-counts'
export const PIN_LAYER = 'station-pins'

const MIN_ZOOM = 9
/** Từ mức này backend chỉ gom các trạm trùng hẳn một vị trí. */
const MAX_ZOOM = 15
const ZOOM_STEP = 2
const RETRY_MS = 15_000
const PIN_TEXT_PX = 13

export type ClusterAction = { type: 'zoom'; zoom: number } | { type: 'list'; at: LatLng }

/** Cụm trùng một vị trí thì phóng to cũng không tách, phải mở danh sách. */
export const clusterAction = ({ same_place }: { same_place: boolean }, at: LatLng, zoom: number): ClusterAction =>
  same_place || zoom >= MAX_ZOOM ? { type: 'list', at } : { type: 'zoom', zoom: Math.min(zoom + ZOOM_STEP, MAX_ZOOM) }

/** Phải cho cùng kết quả với `pinText` và `pinTone` của feature stations. */
export const pinTextExpression: ExpressionSpecification = [
  'match', ['get', 'status'],
  'maintenance', statusLabel.maintenance,
  'planned', statusLabel.planned,
  'closed', statusLabel.closed,
  ['number-format', ['get', 'free'], { locale: 'vi-VN' }],
]
const byTone = (kind: StationKind): ExpressionSpecification => {
  const image = (tone: StationTone) => pinImage(kind, tone)
  return [
    'case',
    ['!=', ['get', 'status'], 'operational'], image('inactive'),
    ['==', ['get', 'free'], 0], image('danger'),
    image('normal'),
  ]
}

const isCluster: FilterSpecification = ['has', 'count']
/** Trạm đang chọn đã có ghim riêng nằm trên cùng. */
const pinFilter = (hiddenIds: string[]): FilterSpecification => [
  'all', ['has', 'id'], ['!', ['in', ['get', 'id'], ['literal', hiddenIds]]],
]

/** Thêm nguồn ô vector và ba lớp trạm, nằm dưới xe đang chọn. */
export function addStationLayers(map: MapLibreMap, categories: StationCategory[]) {
  addPinImages(map)
  map.addSource(SOURCE, {
    type: 'vector',
    tiles: [tilesUrl(categories)],
    minzoom: MIN_ZOOM,
    maxzoom: MAX_ZOOM,
  })
  map.addLayer(
    {
      id: CLUSTER_LAYER,
      type: 'circle',
      source: SOURCE,
      'source-layer': 'stations',
      filter: isCluster,
      paint: {
        'circle-color': readToken('--color-action'),
        'circle-radius': ['step', ['get', 'count'], 13, 10, 16, 100, 20, 1000, 25],
        'circle-stroke-color': readToken('--color-white'),
        'circle-stroke-width': 2,
      },
    },
    SELECTED_LAYER,
  )
  map.addLayer(
    {
      id: CLUSTER_COUNT_LAYER,
      type: 'symbol',
      source: SOURCE,
      'source-layer': 'stations',
      filter: isCluster,
      layout: {
        'text-field': ['number-format', ['get', 'count'], { locale: 'vi-VN' }],
        'text-font': ['Noto Sans Regular'],
        'text-size': PIN_TEXT_PX,
        'text-allow-overlap': true,
        'text-ignore-placement': true,
      },
      paint: { 'text-color': readToken('--color-white') },
    },
    SELECTED_LAYER,
  )
  map.addLayer(
    {
      id: PIN_LAYER,
      type: 'symbol',
      source: SOURCE,
      'source-layer': 'stations',
      filter: pinFilter([]),
      layout: {
        'icon-image': ['match', ['get', 'kind'], 'swap', byTone('swap'), byTone('charging')],
        'icon-text-fit': 'both',
        'icon-allow-overlap': true,
        'icon-ignore-placement': true,
        'text-field': pinTextExpression,
        'text-font': ['Noto Sans Regular'],
        'text-size': PIN_TEXT_PX,
        'text-offset': [PIN_TEXT_SHIFT_PX / PIN_TEXT_PX, 0],
        'text-allow-overlap': true,
        'text-ignore-placement': true,
      },
      paint: { 'text-color': readToken('--color-white') },
    },
    SELECTED_LAYER,
  )
  retryFailedTiles(map, categories)
}

const tilesUrl = (categories: StationCategory[]) => stationTilesUrl(categoryParam(categories))

/** Đổi nhóm trạm thì ô cũ không còn đúng, phải tải lại. */
export function setStationCategories(map: MapLibreMap, categories: StationCategory[]) {
  map.getSource<VectorTileSource>(SOURCE)?.setTiles([tilesUrl(categories)])
}

/** MapLibre không tự tải lại ô đã lỗi. API chạy lại thì ghim phải tự hiện ra. */
function retryFailedTiles(map: MapLibreMap, categories: StationCategory[]) {
  let timer: ReturnType<typeof setTimeout> | undefined
  map.on('error', (event) => {
    if (!('sourceId' in event) || event.sourceId !== SOURCE) return
    timer ??= setTimeout(() => {
      timer = undefined
      setStationCategories(map, categories)
    }, RETRY_MS)
  })
  map.on('remove', () => clearTimeout(timer))
}

export function showStationLayers(map: MapLibreMap, visible: boolean) {
  for (const layer of [CLUSTER_LAYER, CLUSTER_COUNT_LAYER, PIN_LAYER]) {
    map.setLayoutProperty(layer, 'visibility', visible ? 'visible' : 'none')
  }
}

export function dimStationLayers(map: MapLibreMap, dimmed: boolean) {
  const opacity = dimmed ? 0.35 : 1
  map.setPaintProperty(CLUSTER_LAYER, 'circle-opacity', opacity)
  map.setPaintProperty(CLUSTER_LAYER, 'circle-stroke-opacity', opacity)
  map.setPaintProperty(CLUSTER_COUNT_LAYER, 'text-opacity', opacity)
  map.setPaintProperty(PIN_LAYER, 'icon-opacity', opacity)
  map.setPaintProperty(PIN_LAYER, 'text-opacity', opacity)
}

export const hideStationPins = (map: MapLibreMap, ids: string[]) => map.setFilter(PIN_LAYER, pinFilter(ids))
