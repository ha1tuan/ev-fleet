import clsx from 'clsx'
import type { GeoJSONSource, Map as MapLibreMap, MapMouseEvent } from 'maplibre-gl'
import { useEffect, useEffectEvent, useState } from 'react'
import type { DemandCell } from '@/features/demand'
import type { Vehicle } from '@/features/vehicles'
import { useBaseMap } from '@/shared/map'
import { Button } from '@/shared/ui/Button'
import { addFleetLayers, DEMAND_LAYER, VEHICLE_LAYER, type LayerVisibility } from '../model/fleetLayers'
import { demandFeatures, vehicleFeatures } from '../model/geojson'
import type { SlotFilter } from '../model/mapFilters'
import { addRouteLayer, setRoute } from '../model/routeLayer'
import type { LatLngPoint, RouteBounds } from '../model/routeTypes'
import {
  addStationLayers,
  CLUSTER_LAYER,
  clusterAction,
  setSlotFilter,
  showStationLayers,
} from '../model/stationLayers'
import styles from './FleetMap.module.scss'
import { ZoomControl } from './ZoomControl'

type Props = {
  vehicles: Vehicle[]
  demandCells: DemandCell[]
  layers: LayerVisibility
  /** Lọc trạm theo chỗ trống. */
  slots?: SlotFilter
  /** Hình dạng đường đang hiện. Mảng rỗng là không có đường. */
  routePoints: LatLngPoint[]
  /** Khung bao của đường vừa tìm được; đổi là zoom lại cho vừa đường. */
  routeBounds?: RouteBounds
  /** Báo tọa độ vừa bấm để bảng tìm đường điền vào ô đang chọn. */
  onPickPoint?: (point: LatLngPoint) => void
}

const setData = (map: MapLibreMap, id: string, data: Parameters<GeoJSONSource['setData']>[0]) =>
  map.getSource<GeoJSONSource>(id)?.setData(data)

const FIT_PADDING_PX = 64

const motionMs = () => (matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 700)

export function FleetMap({ vehicles, demandCells, layers, slots, routePoints, routeBounds, onPickPoint }: Props) {
  const { ref, map, status, retry } = useBaseMap()
  const [overCluster, setOverCluster] = useState(false)

  // Bấm vào cụm thì phóng to để cụm tách ra; ghim lẻ không mở gì.
  const zoomCluster = useEffectEvent((target: MapLibreMap, event: MapMouseEvent) => {
    const [feature] = target.queryRenderedFeatures(event.point, { layers: [CLUSTER_LAYER] })
    if (!feature || feature.geometry.type !== 'Point') return
    const [lng, lat] = feature.geometry.coordinates
    target.easeTo({ center: [lng, lat], ...clusterAction(target.getZoom()), duration: motionMs() })
  })

  // Bọc trong useEffectEvent để lớp chỉ tạo một lần, vẫn lấy được bộ lọc mới nhất.
  const initLayers = useEffectEvent((target: MapLibreMap) => {
    addFleetLayers(target)
    // Trên lớp nhu cầu, dưới ghim xe và trạm.
    addRouteLayer(target)
    addStationLayers(target, slots)
  })

  const pickPoint = useEffectEvent((event: MapMouseEvent) => {
    onPickPoint?.({ lat: event.lngLat.lat, lng: event.lngLat.lng })
  })
  useEffect(() => {
    if (!map) return
    initLayers(map)
    map.on('click', (event) => {
      zoomCluster(map, event)
      pickPoint(event)
    })
    map.on('mouseenter', [CLUSTER_LAYER], () => setOverCluster(true))
    map.on('mouseleave', [CLUSTER_LAYER], () => setOverCluster(false))
  }, [map])

  useEffect(() => {
    if (map) setData(map, VEHICLE_LAYER, vehicleFeatures(vehicles))
  }, [map, vehicles])

  useEffect(() => {
    if (map) setData(map, DEMAND_LAYER, demandFeatures(demandCells))
  }, [map, demandCells])

  useEffect(() => {
    if (map) setRoute(map, routePoints)
  }, [map, routePoints])

  // Bản đồ và kết quả không đến cùng lúc, nên effect phải chịu được cả hai thứ tự.
  useEffect(() => {
    if (!map || !routeBounds) return
    map.fitBounds(
      [
        [routeBounds.min_lng, routeBounds.min_lat],
        [routeBounds.max_lng, routeBounds.max_lat],
      ],
      { padding: FIT_PADDING_PX, duration: motionMs() },
    )
  }, [map, routeBounds])

  useEffect(() => {
    if (!map) return
    map.setLayoutProperty(VEHICLE_LAYER, 'visibility', layers.vehicles ? 'visible' : 'none')
    map.setLayoutProperty(DEMAND_LAYER, 'visibility', layers.demand ? 'visible' : 'none')
    showStationLayers(map, layers.stations)
    setSlotFilter(map, slots, layers.stations)
  }, [map, layers.vehicles, layers.demand, layers.stations, slots])

  return (
    <div className="absolute inset-0 bg-map-land">
      <div className={clsx('absolute inset-0', styles.map, overCluster && styles.overItem)}>
        <div ref={ref} className="size-full" />
      </div>
      {map && <ZoomControl map={map} />}
      {status === 'loading' && (
        <p role="status" className="absolute inset-x-0 top-1/2 text-center">
          Đang tải bản đồ
        </p>
      )}
      {status === 'error' && (
        <div
          role="alert"
          className="absolute inset-0 grid place-content-center justify-items-center gap-2.5 bg-map-land p-6 text-center"
        >
          <h2 className="text-lg font-bold">Không tải được nền bản đồ</h2>
          <p className="max-w-[44ch]">Kiểm tra máy chủ bản đồ đang chạy rồi thử lại.</p>
          <Button tone="primary" onClick={retry}>
            Thử lại
          </Button>
        </div>
      )}
    </div>
  )
}
