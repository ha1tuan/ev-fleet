import { Marker, type Map as MapLibreMap } from 'maplibre-gl'
import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import type { Station } from '@/features/stations'
import { toLngLat } from '../model/geojson'
import { StationPin } from './StationPin'

type Props = { map: MapLibreMap; station: Station; to: string; selected: boolean; dimmed: boolean }

/** MapLibre giữ vị trí của phần tử, React vẽ nội dung bên trong. */
export function StationMarker({ map, station, to, selected, dimmed }: Props) {
  const [element] = useState(() => document.createElement('div'))
  const { lat, lng } = station

  useEffect(() => {
    const marker = new Marker({ element, anchor: 'bottom' }).setLngLat(toLngLat({ lat, lng })).addTo(map)
    // MapLibre gắn vai trò và nhãn mặc định cho khung; bỏ đi để trình đọc màn hình đọc link bên trong.
    for (const name of ['role', 'aria-label', 'tabindex']) element.removeAttribute(name)
    return () => {
      marker.remove()
    }
  }, [map, element, lat, lng])

  useEffect(() => {
    element.classList.toggle('z-10', selected)
  }, [element, selected])

  return createPortal(<StationPin station={station} to={to} selected={selected} dimmed={dimmed} />, element)
}
