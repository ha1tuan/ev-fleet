import { expect, it } from 'vitest'
import { batteryBand } from './battery'

it('xếp mức pin, giá trị đúng ngưỡng thuộc mức trên', () => {
  expect([0, 19, 20, 39, 40, 100].map(batteryBand)).toEqual(['low', 'low', 'mid', 'mid', 'ok', 'ok'])
})
