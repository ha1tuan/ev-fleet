import { describe, expect, it } from 'vitest'
import { statusLabel } from '@/features/stations'
import { clusterAction, pinTextExpression } from './stationLayers'

const at = { lat: 21.01, lng: 105.85 }

describe('bấm vào cụm trạm', () => {
  it('phóng thêm hai mức, dừng ở mức 15 vì từ đó trạm đã tách rời', () => {
    expect(clusterAction({ same_place: false }, at, 11)).toEqual({ type: 'zoom', zoom: 13 })
    expect(clusterAction({ same_place: false }, at, 14)).toEqual({ type: 'zoom', zoom: 15 })
  })
  it('các trạm trùng một vị trí thì mở danh sách', () => {
    expect(clusterAction({ same_place: true }, at, 11)).toEqual({ type: 'list', at })
    expect(clusterAction({ same_place: false }, at, 15.4)).toEqual({ type: 'list', at })
  })
})

it('chữ trên ghim lấy từ cùng bảng nhãn với danh sách', () => {
  const text = JSON.stringify(pinTextExpression)
  for (const status of ['maintenance', 'planned', 'closed'] as const) {
    expect(text).toContain(`"${status}","${statusLabel[status]}"`)
  }
})
