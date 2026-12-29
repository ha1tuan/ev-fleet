import type { ExpressionSpecification, FilterSpecification, Map as MapLibreMap, VectorTileSource } from 'maplibre-gl'
import {
  ALL_CATEGORIES,
  categoryParam,
  stationTilesUrl,
  statusLabel,
  type StationKind,
  type StationTone,
} from '@/features/stations'
import { readToken } from '@/shared/map/readToken'
import type { SlotFilter } from './mapFilters'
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

/** Bấm vào cụm thì phóng to thêm; tới mức 15 là hết, các trạm trùng hẳn vị trí không tách được nữa. */
export const clusterAction = (zoom: number) => ({ zoom: Math.min(zoom + ZOOM_STEP, MAX_ZOOM) })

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

/**
 * Lọc ghim theo chỗ trống. "Hết chỗ" chỉ tính trạm đang hoạt động: trạm bảo trì, sắp mở hay đã
 * đóng cũng có `free` bằng 0 nhưng không phải là hết chỗ.
 */
export const pinFilter = (slots?: SlotFilter): FilterSpecification => {
  if (!slots) return ['has', 'id']
  if (slots === 'free') return ['all', ['has', 'id'], ['>', ['get', 'free'], 0]]
  return ['all', ['has', 'id'], ['==', ['get', 'status'], 'operational'], ['==', ['get', 'free'], 0]]
}

/** Thêm nguồn ô vector và ba lớp trạm. */
export function addStationLayers(map: MapLibreMap, slots?: SlotFilter) {
  addPinImages(map)
  map.addSource(SOURCE, {
    type: 'vector',
    tiles: [tilesUrl()],
    minzoom: MIN_ZOOM,
    maxzoom: MAX_ZOOM,
  })
  map.addLayer({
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
  })
  map.addLayer({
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
  })
  map.addLayer({
      id: PIN_LAYER,
      type: 'symbol',
      source: SOURCE,
      'source-layer': 'stations',
      filter: pinFilter(slots),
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
  })
  retryFailedTiles(map)
}

const tilesUrl = () => stationTilesUrl(categoryParam(ALL_CATEGORIES))

/** MapLibre không tự tải lại ô đã lỗi. API chạy lại thì ghim phải tự hiện ra. */
function retryFailedTiles(map: MapLibreMap) {
  let timer: ReturnType<typeof setTimeout> | undefined
  map.on('error', (event) => {
    if (!('sourceId' in event) || event.sourceId !== SOURCE) return
    timer ??= setTimeout(() => {
      timer = undefined
      map.getSource<VectorTileSource>(SOURCE)?.setTiles([tilesUrl()])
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

/**
 * Áp bộ lọc chỗ trống. Cụm do backend gom sẵn, không mang số chỗ trống nên không lọc được:
 * đang lọc thì ẩn cụm đi, phóng to mới thấy từng trạm.
 */
export function setSlotFilter(map: MapLibreMap, slots: SlotFilter | undefined, stationsVisible: boolean) {
  map.setFilter(PIN_LAYER, pinFilter(slots))
  const clustersVisible = stationsVisible && !slots
  for (const layer of [CLUSTER_LAYER, CLUSTER_COUNT_LAYER]) {
    map.setLayoutProperty(layer, 'visibility', clustersVisible ? 'visible' : 'none')
  }
}
