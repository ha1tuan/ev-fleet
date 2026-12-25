import { Marker, type Map as MapLibreMap } from 'maplibre-gl'
import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { toLngLat } from '../model/geojson'
import { StationPin, type PinnedStation } from './StationPin'

type Props = PinnedStation & { map: MapLibreMap; to: string }

/** Ghim của trạm đang chọn. MapLibre giữ vị trí của phần tử, React vẽ nội dung bên trong. */
export function StationMarker({ map, ...pin }: Props) {
  const [element] = useState(() => document.createElement('div'))
  const { lat, lng } = pin.station

  useEffect(() => {
    const marker = new Marker({ element, anchor: 'bottom' }).setLngLat(toLngLat({ lat, lng })).addTo(map)
    // MapLibre gắn vai trò và nhãn mặc định cho khung; bỏ đi để trình đọc màn hình đọc link bên trong.
    for (const name of ['role', 'aria-label', 'tabindex']) element.removeAttribute(name)
    return () => {
      marker.remove()
    }
  }, [map, element, lat, lng])

  return createPortal(<StationPin {...pin} />, element)
}
