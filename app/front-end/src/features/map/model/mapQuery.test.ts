import { describe, expect, it } from 'vitest'
import { ALL_CATEGORIES } from '@/features/stations'
import { mapLink, matches, readMapQuery } from './mapQuery'

describe('trạng thái bản đồ trên URL', () => {
  it('bỏ qua giá trị lạ', () => {
    expect(readMapQuery(new URLSearchParams('tab=x&band=y&q='))).toEqual({ tab: 'stations', categories: ALL_CATEGORIES, pages: 1 })
  })
  it('chọn mục mới thì bỏ mục cũ, giữ bộ lọc', () => {
    const query = readMapQuery(new URLSearchParams('tab=vehicles&band=low&vehicle=V1'))
    expect(mapLink(query, { proposal: 'P1' })).toBe('/map?tab=vehicles&band=low&proposal=P1')
    expect(mapLink(query, {})).toBe('/map?tab=vehicles&band=low')
    expect(mapLink({ tab: 'stations', categories: ALL_CATEGORIES, pages: 1 }, {})).toBe('/map')
  })
  it('đọc nhóm trạm trên URL, bỏ qua mã lạ', () => {
    expect(readMapQuery(new URLSearchParams('')).categories).toEqual(ALL_CATEGORIES)
    expect(readMapQuery(new URLSearchParams('cat=swap,xe_dap')).categories).toEqual(['swap'])
    expect(readMapQuery(new URLSearchParams('cat=')).categories).toEqual([])
  })
  it('chọn đủ ba nhóm thì không ghi cat lên URL', () => {
    const query = readMapQuery(new URLSearchParams(''))
    expect(mapLink(query, {})).toBe('/map')
    // URLSearchParams mã hóa dấu phẩy, giống tham số at.
    expect(mapLink(query, { categories: ['swap', 'charging_car'] })).toBe('/map?cat=swap%2Ccharging_car')
    expect(mapLink(query, { categories: [] })).toBe('/map?cat=')
  })

  it('đọc vị trí đã chọn, bỏ qua vị trí sai', () => {
    const at = (value: string) => readMapQuery(new URLSearchParams({ at: value })).at
    expect(at('21.0114,105.85')).toEqual({ lat: 21.0114, lng: 105.85 })
    for (const bad of ['abc', '21', '999,1', '21,181', '21,', ',105', '21,105,3', 'NaN,105']) expect(at(bad)).toBeUndefined()
  })
  it('chọn trạm thì giữ vị trí, đổi tab thì bỏ', () => {
    const query = readMapQuery(new URLSearchParams('at=21.0114,105.85&pages=3'))
    expect(mapLink(query, { station: 'S' })).toBe('/map?at=21.0114%2C105.85&pages=3&station=S')
    expect(mapLink(query, { tab: 'vehicles' })).toBe('/map?tab=vehicles')
    expect(mapLink(query, { at: undefined })).toBe('/map')
  })
  it('số trang nằm trong 1 đến 10, tìm chữ khác thì về trang đầu', () => {
    const pages = (value: string) => readMapQuery(new URLSearchParams({ pages: value })).pages
    expect(['0', 'x', '-2', '1.5', '99', '4'].map(pages)).toEqual([1, 1, 1, 1, 10, 4])
    const query = readMapQuery(new URLSearchParams('tab=vehicles&q=a&pages=3'))
    expect(mapLink(query, { q: 'b' })).toBe('/map?tab=vehicles&q=b')
    expect(mapLink(query, { pages: 4 })).toBe('/map?tab=vehicles&q=a&pages=4')
  })
  it('chỉ tab Xe mới tìm theo chữ, tab Trạm bỏ q', () => {
    expect(readMapQuery(new URLSearchParams('q=a')).q).toBeUndefined()
    expect(readMapQuery(new URLSearchParams('tab=vehicles&q=a')).q).toBe('a')
    const vehicles = readMapQuery(new URLSearchParams('tab=vehicles&q=a'))
    expect(mapLink(vehicles, { tab: 'stations' })).toBe('/map')
  })
  it('tìm không phân biệt hoa thường, kể cả chữ có dấu', () => {
    expect(matches('Bến xe Mỹ Đình', ' mỹ đình ')).toBe(true)
    expect(matches('Bến xe Mỹ Đình', 'gia lâm')).toBe(false)
  })
})
