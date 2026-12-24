import clsx from 'clsx'
import type { GeoJSONSource, Map as MapLibreMap, MapLayerMouseEvent } from 'maplibre-gl'
import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import type { DemandCell } from '@/features/demand'
import type { ProposalView } from '@/features/proposals'
import type { Station } from '@/features/stations'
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
import styles from './FleetMap.module.scss'
import { StationMarker } from './StationMarker'
import { ZoomControl } from './ZoomControl'

const DETAIL_ZOOM = 14
const WIDE_PX = 794

type Props = {
  vehicles: Vehicle[]
  stations: Station[]
  demandCells: DemandCell[]
  layers: LayerVisibility
  query: MapQuery
  station?: Station
  vehicle?: Vehicle
  view?: ProposalView
}

const setData = (map: MapLibreMap, id: string, data: Parameters<GeoJSONSource['setData']>[0]) =>
  map.getSource<GeoJSONSource>(id)?.setData(data)

// Chừa chỗ cho khung bên trái (màn hình rộng) hoặc khung bên dưới (màn hình hẹp).
function viewPadding(map: MapLibreMap) {
  const { clientWidth, clientHeight } = map.getContainer()
  return clientWidth > WIDE_PX
    ? { left: 450, top: 90, right: 80, bottom: 90 }
    : { left: 40, top: 70, right: 40, bottom: clientHeight * 0.5 }
}

export function FleetMap({ vehicles, stations, demandCells, layers, query, station, vehicle, view }: Props) {
  const { ref, map, status, retry } = useBaseMap()
  const navigate = useNavigate()
  const [overVehicle, setOverVehicle] = useState(false)
  const framedMap = useRef<MapLibreMap>(null)

  const origin = view?.vehicle ?? view?.from
  const highlighted = view?.vehicle ?? vehicle
  const highlightedId = highlighted?.id ?? ''
  const focusKey = [view?.proposal.id, station?.id, vehicle?.id].join('|')

  const openVehicle = useEffectEvent((event: MapLayerMouseEvent) => {
    const id: unknown = event.features?.[0]?.properties.id
    if (typeof id === 'string') void navigate(mapLink(query, { tab: 'vehicles', vehicle: id }))
  })

  useEffect(() => {
    if (!map) return
    addFleetLayers(map)
    map.on('click', VEHICLE_LAYER, (event) => openVehicle(event))
    map.on('mouseenter', VEHICLE_LAYER, () => setOverVehicle(true))
    map.on('mouseleave', VEHICLE_LAYER, () => setOverVehicle(false))
  }, [map])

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
  }, [map, layers.vehicles, layers.demand])

  useEffect(() => {
    map?.setFilter(SELECTED_LAYER, ['==', ['get', 'id'], highlightedId])
  }, [map, highlightedId])

  // Khi xem một đề xuất: nối hai đầu và làm mờ xe khác.
  const destination = view?.to
  useEffect(() => {
    if (!map) return
    setData(map, LINK_SOURCE, lineFeatures(origin && destination ? [origin, destination] : undefined))
    map.setPaintProperty(VEHICLE_LAYER, 'circle-opacity', destination ? 0.3 : 1)
    map.setPaintProperty(VEHICLE_LAYER, 'circle-stroke-opacity', destination ? 0.3 : 1)
  }, [map, origin, destination])

  const moveCamera = useEffectEvent((target: MapLibreMap) => {
    const padding = viewPadding(target)
    const first = framedMap.current !== target
    framedMap.current = target
    const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches
    const duration = first || reduced ? 0 : 700
    const point = station ?? vehicle
    if (view) {
      const ends = origin ? [origin, view.to] : [view.to]
      target.fitBounds(boundsOf(ends), { padding, maxZoom: 14.5, duration })
    } else if (point) {
      target.easeTo({ center: toLngLat(point), zoom: Math.max(target.getZoom(), DETAIL_ZOOM), padding, duration })
    } else if (first && stations.length > 0) {
      target.fitBounds(boundsOf(stations), { padding, duration })
    }
  })
  // Chỉ di chuyển khi đổi mục đang chọn, không giật khi dữ liệu được tải lại.
  useEffect(() => {
    if (map) moveCamera(map)
  }, [map, focusKey])

  const isEnd = (s: Station) => s.id === view?.to.id || s.id === view?.from?.id
  const isSelected = (s: Station) => s.id === station?.id || isEnd(s)

  return (
    <div className="absolute inset-0 bg-map-land">
      <div className={clsx('absolute inset-0', styles.map, overVehicle && styles.overVehicle)}>
        <div ref={ref} className="size-full" />
      </div>
      {map &&
        stations
          .filter((s) => layers.stations || isSelected(s))
          .map((s) => (
            <StationMarker
              key={s.id}
              map={map}
              station={s}
              to={mapLink(query, { station: s.id })}
              selected={isSelected(s)}
              dimmed={Boolean(view) && !isEnd(s)}
            />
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
