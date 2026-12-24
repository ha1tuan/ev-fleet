import { expect, it } from 'vitest'
import { distanceMeters } from './geo'

it('tính khoảng cách đường chim bay', () => {
  expect(distanceMeters({ lat: 21, lng: 105 }, { lat: 21, lng: 105 })).toBe(0)
  expect(distanceMeters({ lat: 21, lng: 105 }, { lat: 22, lng: 105 })).toBeCloseTo(111_195, -2)
})
