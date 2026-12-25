import { ALL_CATEGORIES } from '@/features/stations'
import { expect, it } from 'vitest'
import type { Vehicle } from '@/features/vehicles'
import { readMapQuery } from './mapQuery'
import { nearbyQuery, pickSelection } from './selection'
import { listingQuery, listStationPages, pageRequests } from './stationPages'

it('gộp các trang thành ít request, không quá 100 dòng mỗi request', () => {
  expect(pageRequests(1)).toEqual([{ page: 1, page_size: 20 }])
  expect(pageRequests(5)).toEqual([{ page: 1, page_size: 100 }])
  expect(pageRequests(6)).toEqual([{ page: 1, page_size: 100 }, { page: 2, page_size: 100 }])
  expect(pageRequests(10)).toHaveLength(2)
})

const car: Vehicle = { id: 'V', type: 'car', plate: '', battery_pct: 9, range_m: 1, activity: 'idle', lat: 21, lng: 105 }

it('ô tô tìm trạm sạc ô tô, xe máy tìm điểm đổi pin', () => {
  expect(nearbyQuery(car)).toMatchObject({ kind: 'charging', vehicle_type: 'car', has_free: true, sort_by: 'distance' })
  expect(nearbyQuery({ ...car, type: 'bike' })).toMatchObject({ kind: 'swap', near_lat: 21, near_lng: 105 })
  expect(nearbyQuery({ ...car, type: 'bike' })).not.toHaveProperty('vehicle_type')
})

it('chọn trạm thắng chọn xe, đề xuất lạ thì bỏ qua', () => {
  const pick = (search: string) => pickSelection(readMapQuery(new URLSearchParams(search)), [], [car])
  expect(pick('station=S&vehicle=V&proposal=X')).toEqual({ detailId: 'S' })
  expect(pick('vehicle=V')).toEqual({ vehicle: car })
  expect(pick('vehicle=X')).toEqual({})
})

it('chưa chọn vị trí thì xếp trạm còn nhiều chỗ lên trước, chọn rồi thì xếp theo khoảng cách', () => {
  // BE mặc định sort_dir='asc', nên thiếu sort_dir là danh sách toàn trạm hết chỗ.
  expect(listingQuery({ at: undefined, categories: ALL_CATEGORIES })).toMatchObject({ sort_by: 'free', sort_dir: 'desc' })
  expect(listingQuery({ at: { lat: 21, lng: 105 }, categories: ALL_CATEGORIES })).toMatchObject({
    sort_by: 'distance', sort_dir: 'asc', near_lat: 21, near_lng: 105,
  })
})

it('lọc đủ ba nhóm thì không gửi categories, lọc ít hơn thì gửi danh sách', () => {
  const base = { at: undefined } as const
  expect(listingQuery({ ...base, categories: ALL_CATEGORIES }).categories).toBeUndefined()
  expect(listingQuery({ ...base, categories: ['swap'] }).categories).toEqual(['swap'])
})

it('không chọn nhóm nào thì trả danh sách rỗng, không gọi API', async () => {
  const page = await listStationPages({ at: undefined, categories: [], pages: 1 })
  expect(page).toMatchObject({ items: [], total: 0 })
})

it('không gửi search: bản đồ không tìm trạm theo tên', () => {
  expect('search' in listingQuery({ at: undefined, categories: ALL_CATEGORIES })).toBe(false)
})
