import type { FeatureCollection, LineString, Point, Polygon } from 'geojson'
import type { DemandCell } from '@/features/demand'
import { batteryBand, type Vehicle } from '@/features/vehicles'
import type { LatLng } from '@/shared/lib/geo'

// GeoJSON và MapLibre dùng [lng, lat], ngược với API.
export const toLngLat = ({ lat, lng }: LatLng): [number, number] => [lng, lat]

export const vehicleFeatures = (vehicles: Vehicle[]): FeatureCollection<Point> => ({
  type: 'FeatureCollection',
  features: vehicles.map((v) => ({
    type: 'Feature',
    geometry: { type: 'Point', coordinates: toLngLat(v) },
    // Xe ít pin vẽ sau cùng để nằm trên.
    properties: { id: v.id, band: batteryBand(v.battery_pct), order: -v.battery_pct },
  })),
})

export const demandFeatures = (cells: DemandCell[]): FeatureCollection<Polygon> => ({
  type: 'FeatureCollection',
  features: cells.map((cell) => ({
    type: 'Feature',
    geometry: { type: 'Polygon', coordinates: [[...cell.boundary, cell.boundary[0]].map(toLngLat)] },
    properties: { level: cell.level },
  })),
})

export const lineFeatures = (line?: [LatLng, LatLng]): FeatureCollection<LineString> => ({
  type: 'FeatureCollection',
  features: line
    ? [{ type: 'Feature', geometry: { type: 'LineString', coordinates: line.map(toLngLat) }, properties: {} }]
    : [],
})

export const boundsOf = (points: LatLng[]): [[number, number], [number, number]] => {
  const lats = points.map((p) => p.lat)
  const lngs = points.map((p) => p.lng)
  return [
    [Math.min(...lngs), Math.min(...lats)],
    [Math.max(...lngs), Math.max(...lats)],
  ]
}
