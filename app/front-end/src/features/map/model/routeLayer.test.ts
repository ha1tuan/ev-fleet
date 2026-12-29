import { describe, expect, it } from 'vitest'
import { routeLine } from './routeLayer'

describe('hình dạng đường gửi cho MapLibre', () => {
  it('đổi {lat, lng} của API sang [lng, lat] của GeoJSON', () => {
    expect(
      routeLine([
        { lat: 21.028501, lng: 105.853875 },
        { lat: 21.0045, lng: 105.843 },
      ]),
    ).toEqual({
      type: 'Feature',
      properties: {},
      geometry: { type: 'LineString', coordinates: [[105.853875, 21.028501], [105.843, 21.0045]] },
    })
  })

  it('không có điểm nào thì LineString rỗng, để xóa đường cũ', () => {
    expect(routeLine([]).geometry.coordinates).toEqual([])
  })
})
