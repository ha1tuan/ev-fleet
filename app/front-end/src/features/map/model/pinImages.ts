import type { Map as MapLibreMap } from 'maplibre-gl'
import type { StationKind, StationTone } from '@/features/stations'
import { readToken } from '@/shared/map/readToken'
import { iconPath } from '@/shared/ui/Icon/iconPath'

const SCALE = 2
const HEIGHT = 28
const WIDTH = 44
const RADIUS = 7
/** Chữ nằm từ đây tới sát mép phải, phần bên trái dành cho icon. */
const TEXT_LEFT = 25
const TEXT_RIGHT = 37
const ICON = 17

const kinds: StationKind[] = ['charging', 'swap']
const tones: Record<StationTone, `--color-${string}`> = {
  normal: '--color-action',
  danger: '--color-danger',
  inactive: '--color-inactive',
}

export const pinImage = (kind: StationKind, tone: StationTone) => `station-pin-${kind}-${tone}`

/** Sáu hình nền ghim: hai loại trạm, ba màu. MapLibre kéo giãn phần giữa cho vừa chữ. */
export function addPinImages(map: MapLibreMap) {
  const canvas = document.createElement('canvas')
  canvas.width = WIDTH * SCALE
  canvas.height = HEIGHT * SCALE
  const context = canvas.getContext('2d', { willReadFrequently: true })
  if (!context) return
  context.scale(SCALE, SCALE)
  context.lineCap = 'round'
  context.lineJoin = 'round'
  context.strokeStyle = readToken('--color-white')

  for (const kind of kinds) {
    const icon = new Path2D(iconPath(kind === 'swap' ? 'battery' : 'station'))
    for (const tone of Object.keys(tones) as StationTone[]) {
      context.clearRect(0, 0, WIDTH, HEIGHT)
      context.beginPath()
      context.roundRect(1, 1, WIDTH - 2, HEIGHT - 2, RADIUS)
      context.fillStyle = readToken(tones[tone])
      context.fill()
      context.lineWidth = 2
      context.stroke()

      context.save()
      context.translate(5.5, (HEIGHT - ICON) / 2)
      context.scale(ICON / 20, ICON / 20)
      context.lineWidth = 1.5
      context.stroke(icon)
      context.restore()

      map.addImage(pinImage(kind, tone), context.getImageData(0, 0, canvas.width, canvas.height), {
        pixelRatio: SCALE,
        stretchX: [[TEXT_LEFT * SCALE, TEXT_RIGHT * SCALE]],
        stretchY: [[12 * SCALE, 16 * SCALE]],
        content: [TEXT_LEFT * SCALE, 6 * SCALE, TEXT_RIGHT * SCALE, (HEIGHT - 6) * SCALE],
      })
    }
  }
}

/** Đẩy chữ sang phải để cả ghim, chứ không phải riêng phần chữ, nằm giữa vị trí của trạm. */
export const PIN_TEXT_SHIFT_PX = (TEXT_LEFT - (WIDTH - TEXT_RIGHT)) / 2
