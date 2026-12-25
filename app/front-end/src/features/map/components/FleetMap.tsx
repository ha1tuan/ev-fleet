import clsx from 'clsx'
import type { GeoJSONSource, Map as MapLibreMap, MapMouseEvent } from 'maplibre-gl'
import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import type { DemandCell } from '@/features/demand'
import type { ProposalView } from '@/features/proposals'
import type { StationRef } from '@/features/stations'
import type { Vehicle } from '@/features/vehicles'
import { useBaseMap } from '@/shared/map'
import { Button } from '@/shared/ui/Button'
import {
  addFleetLayers,
  DEMAND_LAYER,
  LINK_SOURCE,
  SELECTED_LAYER,
  VEHICLE_LAYER,
  type LayerVisibility,
} from '../model/fleetLayers'
import { boundsOf, demandFeatures, lineFeatures, toLngLat, vehicleFeatures } from '../model/geojson'
import { mapLink, type MapQuery } from '../model/mapQuery'
import {
  addStationLayers,
  CLUSTER_LAYER,
  clusterAction,
  dimStationLayers,
  hideStationPins,
  PIN_LAYER,
  setStationCategories,
  showStationLayers,
} from '../model/stationLayers'
import styles from './FleetMap.module.scss'
import { StationMarker } from './StationMarker'
import type { PinnedStation } from './StationPin'
import { ZoomControl } from './ZoomControl'

const DETAIL_ZOOM = 14
const WIDE_PX = 794
/** Các lớp bấm được. */
const CLICK_LAYERS = [PIN_LAYER, CLUSTER_LAYER, VEHICLE_LAYER, SELECTED_LAYER]

type Props = {
  vehicles: Vehicle[]
  /** Trạm đang chọn hoặc hai đầu của đề xuất, luôn nổi lên trên. */
  pins: PinnedStation[]
  demandCells: DemandCell[]
  layers: LayerVisibility
  query: MapQuery
  station?: StationRef
  vehicle?: Vehicle
  view?: ProposalView
}

const setData = (map: MapLibreMap, id: string, data: Parameters<GeoJSONSource['setData']>[0]) =>
  map.getSource<GeoJSONSource>(id)?.setData(data)

const motionMs = () => (matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 700)

// Chừa chỗ cho khung bên trái (màn hình rộng) hoặc khung bên dưới (màn hình hẹp).
function viewPadding(map: MapLibreMap) {
  const { clientWidth, clientHeight } = map.getContainer()
  return clientWidth > WIDE_PX
    ? { left: 450, top: 90, right: 80, bottom: 90 }
    : { left: 40, top: 70, right: 40, bottom: clientHeight * 0.5 }
}

export function FleetMap({ vehicles, pins, demandCells, layers, query, station, vehicle, view }: Props) {
  const { ref, map, status, retry } = useBaseMap()
  const navigate = useNavigate()
  const [overItem, setOverItem] = useState(false)
  const framedMap = useRef<MapLibreMap>(null)

  const origin = view?.vehicle ?? view?.from
  const highlighted = view?.vehicle ?? vehicle
  const highlightedId = highlighted?.id ?? ''
  const { at, categories } = query
  const categoryKey = categories.join(',')
  const focusKey = [view?.proposal.id, station?.id, vehicle?.id, at?.lat, at?.lng].join('|')

  // Các lớp chồng lên nhau: chỉ mở mục nằm trên cùng.
  const openItem = useEffectEvent((target: MapLibreMap, event: MapMouseEvent) => {
    const [feature] = target.queryRenderedFeatures(event.point, { layers: CLICK_LAYERS })
    if (!feature) return
    const { id, same_place } = feature.properties as { id?: string; same_place?: boolean }
    if (feature.layer.id === CLUSTER_LAYER && feature.geometry.type === 'Point') {
      const [lng, lat] = feature.geometry.coordinates.map((value) => Number(value.toFixed(5)))
      const action = clusterAction({ same_place: same_place === true }, { lat, lng }, target.getZoom())
      if (action.type === 'list') void navigate(mapLink(query, { tab: 'stations', q: undefined, at: action.at }))
      else target.easeTo({ center: [lng, lat], zoom: action.zoom, duration: motionMs() })
    } else if (id) {
      const isStation = feature.layer.id === PIN_LAYER
      void navigate(mapLink(query, isStation ? { station: id } : { tab: 'vehicles', vehicle: id }))
    }
  })

  // Bọc trong useEffectEvent để lớp chỉ tạo một lần, vẫn lấy được bộ lọc mới nhất.
  const initLayers = useEffectEvent((target: MapLibreMap) => {
    addFleetLayers(target)
    addStationLayers(target, categories)
  })
  useEffect(() => {
    if (!map) return
    initLayers(map)
    map.on('click', (event) => openItem(map, event))
    map.on('mouseenter', CLICK_LAYERS, () => setOverItem(true))
    map.on('mouseleave', CLICK_LAYERS, () => setOverItem(false))
  }, [map])

  // Lần đầu đã truyền trong addStationLayers, nên chỉ chạy khi người dùng đổi bộ lọc.
  const firstRender = useRef(true)
  const applyCategories = useEffectEvent((target: MapLibreMap) => setStationCategories(target, categories))
  useEffect(() => {
    if (!map) return
    if (firstRender.current) {
      firstRender.current = false
      return
    }
    applyCategories(map)
  }, [map, categoryKey])

  useEffect(() => {
    if (map) setData(map, VEHICLE_LAYER, vehicleFeatures(vehicles))
  }, [map, vehicles])

  useEffect(() => {
    if (map) setData(map, DEMAND_LAYER, demandFeatures(demandCells))
  }, [map, demandCells])

  useEffect(() => {
    if (!map) return
    map.setLayoutProperty(VEHICLE_LAYER, 'visibility', layers.vehicles ? 'visible' : 'none')
    map.setLayoutProperty(DEMAND_LAYER, 'visibility', layers.demand ? 'visible' : 'none')
    // Bỏ chọn hết nhóm thì bản đồ không còn trạm nào để hiện.
    showStationLayers(map, layers.stations && categoryKey !== '')
  }, [map, layers.vehicles, layers.demand, layers.stations, categoryKey])

  const pinnedIds = pins.map((pin) => pin.station.id).join('|')
  useEffect(() => {
    if (map) hideStationPins(map, pinnedIds.split('|'))
  }, [map, pinnedIds])

  useEffect(() => {
    map?.setFilter(SELECTED_LAYER, ['==', ['get', 'id'], highlightedId])
  }, [map, highlightedId])

  // Khi xem một đề xuất: nối hai đầu và làm mờ xe, trạm khác.
  const destination = view?.to
  useEffect(() => {
    if (!map) return
    setData(map, LINK_SOURCE, lineFeatures(origin && destination ? [origin, destination] : undefined))
    map.setPaintProperty(VEHICLE_LAYER, 'circle-opacity', destination ? 0.3 : 1)
    map.setPaintProperty(VEHICLE_LAYER, 'circle-stroke-opacity', destination ? 0.3 : 1)
    dimStationLayers(map, destination !== undefined)
  }, [map, origin, destination])

  const moveCamera = useEffectEvent((target: MapLibreMap) => {
    const padding = viewPadding(target)
    const first = framedMap.current !== target
    framedMap.current = target
    const duration = first ? 0 : motionMs()
    const point = station ?? vehicle ?? at
    if (view) {
      const ends = origin ? [origin, view.to] : [view.to]
      target.fitBounds(boundsOf(ends), { padding, maxZoom: 14.5, duration })
    } else if (point) {
      target.easeTo({ center: toLngLat(point), zoom: Math.max(target.getZoom(), DETAIL_ZOOM), padding, duration })
    } else if (first) {
      target.jumpTo({ padding })
    }
  })
  // Chỉ di chuyển khi đổi mục đang chọn, không giật khi dữ liệu được tải lại.
  useEffect(() => {
    if (map) moveCamera(map)
  }, [map, focusKey])

  return (
    <div className="absolute inset-0 bg-map-land">
      <div className={clsx('absolute inset-0', styles.map, overItem && styles.overItem)}>
        <div ref={ref} className="size-full" />
      </div>
      {map &&
        pins.map((pin) => (
          <StationMarker key={pin.station.id} map={map} to={mapLink(query, { station: pin.station.id })} {...pin} />
        ))}
      {map && <ZoomControl map={map} />}
      {status === 'loading' && (
        <p role="status" className="absolute inset-x-0 top-1/4 text-center md:top-1/2 md:left-98">
          Đang tải bản đồ
        </p>
      )}
      {status === 'error' && (
        <div
          role="alert"
          className="absolute inset-0 bottom-1/2 grid place-content-center justify-items-center gap-2.5 bg-map-land p-6 text-center md:bottom-0 md:left-98"
        >
          <h2 className="text-lg font-bold">Không tải được nền bản đồ</h2>
          <p className="max-w-[44ch]">
            Kiểm tra máy chủ bản đồ đang chạy rồi thử lại. Danh sách trạm và xe vẫn dùng được.
          </p>
          <Button tone="primary" onClick={retry}>
            Thử lại
          </Button>
        </div>
      )}
    </div>
  )
}
