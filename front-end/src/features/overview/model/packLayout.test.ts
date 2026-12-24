import { expect, it } from 'vitest'
import type { Vehicle } from '@/features/vehicles'
import { layoutPack } from './packLayout'

const fleet = [0, 4, 20, 55, 99, 100].map(
  (battery_pct, i): Vehicle => ({
    id: String(i), type: 'car', plate: '', battery_pct, range_m: 0, activity: 'idle', lat: 0, lng: 0,
  }),
)

it('mỗi xe một ô, nằm trong khung và đúng cột mức pin', () => {
  const pack = layoutPack(fleet, fleet, 1000)
  expect(pack.cells).toHaveLength(fleet.length)
  expect(new Set(pack.cells.map((c) => `${c.x},${c.y}`)).size).toBe(fleet.length)
  for (const { vehicle, x, y } of pack.cells) {
    expect(x).toBeGreaterThanOrEqual(pack.at(Math.min(95, Math.floor(vehicle.battery_pct / 5) * 5)))
    expect(x + pack.cellWidth).toBeLessThanOrEqual(pack.inner + 2)
    expect(y).toBeGreaterThan(0)
  }
})
it('lọc bớt xe không làm đổi chiều cao', () => {
  expect(layoutPack(fleet.slice(0, 1), fleet, 1000).height).toBe(layoutPack(fleet, fleet, 1000).height)
})
