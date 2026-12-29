import { describe, expect, it } from 'vitest'
import { pinBandOf, pinBands, slotFilters } from './mapFilters'

describe('bộ lọc của bản đồ', () => {
  it('chia mức pin thành 0–30, 30–60, 60–100', () => {
    expect([0, 29, 30, 59, 60, 100].map(pinBandOf)).toEqual(['low', 'low', 'mid', 'mid', 'high', 'high'])
  })

  it('nhãn mức pin nói đúng ngưỡng', () => {
    expect(pinBands.map((band) => band.label)).toEqual(['Dưới 30%', '30 đến 60%', 'Từ 60% trở lên'])
  })

  it('trạm lọc theo còn chỗ hay hết chỗ', () => {
    expect(slotFilters.map((slot) => slot.key)).toEqual(['free', 'full'])
  })
})
