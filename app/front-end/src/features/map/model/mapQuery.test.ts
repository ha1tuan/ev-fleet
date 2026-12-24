import { describe, expect, it } from 'vitest'
import { mapLink, matches, readMapQuery } from './mapQuery'

describe('trạng thái bản đồ trên URL', () => {
  it('bỏ qua giá trị lạ', () => {
    expect(readMapQuery(new URLSearchParams('tab=x&band=y&q='))).toEqual({ tab: 'stations' })
  })
  it('chọn mục mới thì bỏ mục cũ, giữ bộ lọc', () => {
    const query = readMapQuery(new URLSearchParams('tab=vehicles&band=low&vehicle=V1'))
    expect(mapLink(query, { proposal: 'P1' })).toBe('/map?tab=vehicles&band=low&proposal=P1')
    expect(mapLink(query, {})).toBe('/map?tab=vehicles&band=low')
    expect(mapLink({ tab: 'stations' }, {})).toBe('/map')
  })
  it('tìm không phân biệt hoa thường, kể cả chữ có dấu', () => {
    expect(matches('Bến xe Mỹ Đình', ' mỹ đình ')).toBe(true)
    expect(matches('Bến xe Mỹ Đình', 'gia lâm')).toBe(false)
  })
})
