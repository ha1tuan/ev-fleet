import { AttributionControl, Map as MapLibreMap, setWorkerUrl } from 'maplibre-gl'
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url'
import 'maplibre-gl/dist/maplibre-gl.css'
import { useCallback, useEffect, useRef, useState } from 'react'
import { tintStyle } from './tintStyle'

setWorkerUrl(workerUrl)

const styleUrl = import.meta.env.VITE_MAP_STYLE
// MapLibre 6 cần WebGL2.
const canDraw = Boolean(styleUrl && document.createElement('canvas').getContext('webgl2'))

const HANOI: [number, number] = [105.834, 21.018]
const BOUNDS: [[number, number], [number, number]] = [
  [105.2, 20.5],
  [106.1, 21.45],
]

type State = { map: MapLibreMap | null; status: 'loading' | 'ready' | 'error' }

/** Tạo bản đồ nền Hà Nội trong phần tử gắn `ref`. `map` chỉ khác null khi đã thêm được lớp dữ liệu. */
export function useBaseMap() {
  const ref = useRef<HTMLDivElement>(null)
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<State>({ map: null, status: canDraw ? 'loading' : 'error' })

  useEffect(() => {
    if (!ref.current || !styleUrl || !canDraw) return
    let styled = false
    const map = new MapLibreMap({
      container: ref.current,
      center: HANOI,
      zoom: 12,
      minZoom: 9.5,
      maxZoom: 17,
      maxBounds: BOUNDS,
      dragRotate: false,
      attributionControl: false,
    })
    map.addControl(new AttributionControl({ compact: false }), 'bottom-right')
    map.setStyle(styleUrl, { transformStyle: (_previous, next) => tintStyle(next) })
    map.once('style.load', () => {
      styled = true
      setState({ map, status: 'ready' })
    })
    map.on('error', (event) => {
      // Lỗi của một ô nền lẻ thì bỏ qua; không tải được style thì cả bản đồ không dùng được.
      if (styled) console.warn('Lỗi nền bản đồ', event.error)
      else setState({ map: null, status: 'error' })
    })
    return () => {
      setState({ map: null, status: 'loading' })
      map.remove()
    }
  }, [attempt])

  const retry = useCallback(() => setAttempt((n) => n + 1), [])
  return { ref, ...state, retry }
}
