import type { StyleSpecification } from 'maplibre-gl'
import { readToken } from './readToken'

const widthByZoom = (...stops: number[]) => ['interpolate', ['linear'], ['zoom'], ...stops]

/** Đổi màu nền cho hợp hệ thiết kế ngay khi tải, không sửa style.json trên TileServer. */
export function tintStyle(style: StyleSpecification): StyleSpecification {
  const paint: Record<string, object> = {
    background: { 'background-color': readToken('--color-map-land') },
    water: { 'fill-color': readToken('--color-map-water') },
    park: { 'fill-color': readToken('--color-map-park') },
    building: {
      'fill-color': readToken('--color-map-building'),
      'fill-outline-color': readToken('--color-map-building-line'),
    },
    road_minor: { 'line-color': readToken('--color-map-road'), 'line-width': widthByZoom(11, 0.4, 14, 2, 17, 8) },
    road_secondary: { 'line-color': readToken('--color-map-road'), 'line-width': widthByZoom(10, 0.8, 14, 4, 17, 14) },
    road_primary: {
      'line-color': readToken('--color-map-road-main'),
      'line-width': widthByZoom(9, 0.8, 12, 2, 14, 5, 17, 18),
    },
    road_label: { 'text-color': readToken('--color-muted') },
    place_label: { 'text-color': readToken('--color-ink-soft'), 'text-halo-color': readToken('--color-map-land') },
  }
  const layers = style.layers.map((layer) =>
    paint[layer.id] ? { ...layer, paint: { ...layer.paint, ...paint[layer.id] } } : layer,
  )
  return { ...style, layers: layers as StyleSpecification['layers'] }
}
