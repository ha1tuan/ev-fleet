import { describe, expect, it } from 'vitest'
import { statusLabel } from '@/features/stations'
import { clusterAction, pinFilter } from './stationLayers'

describe('bấm vào cụm trạm', () => {
  it('phóng thêm hai mức, dừng ở mức 15 vì từ đó trạm đã tách rời', () => {
    expect(clusterAction(11)).toEqual({ zoom: 13 })
    expect(clusterAction(14)).toEqual({ zoom: 15 })
    expect(clusterAction(15.4)).toEqual({ zoom: 15 })
  })
})

describe('lọc ghim trạm theo chỗ trống', () => {
  it('không lọc thì hiện mọi ghim', () => {
    expect(JSON.stringify(pinFilter())).not.toContain('free')
  })
  it('còn chỗ là số chỗ lớn hơn 0', () => {
    expect(JSON.stringify(pinFilter('free'))).toContain('[">",["get","free"],0]')
  })
  it('hết chỗ chỉ tính trạm đang hoạt động, không gộp trạm đóng', () => {
    const filter = JSON.stringify(pinFilter('full'))
    expect(filter).toContain('["==",["get","free"],0]')
    expect(filter).toContain('["==",["get","status"],"operational"]')
  })
})

it('chữ trên ghim lấy từ cùng bảng nhãn với danh sách', async () => {
  const { pinTextExpression } = await import('./stationLayers')
  const text = JSON.stringify(pinTextExpression)
  for (const status of ['maintenance', 'planned', 'closed'] as const) {
    expect(text).toContain(`"${status}","${statusLabel[status]}"`)
  }
})
