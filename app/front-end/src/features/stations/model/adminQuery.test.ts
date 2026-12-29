import { expect, it } from 'vitest'
import { adminLink, adminListQuery, findGroup, readAdminQuery } from './adminQuery'

const query = (search: string) => readAdminQuery(new URLSearchParams(search))

it('mỗi nhóm có một khóa trên đường dẫn, khóa lạ thì không có nhóm', () => {
  expect(findGroup('car')?.title).toBe('Trạm sạc ô tô')
  expect(findGroup('swap')?.category).toBe('swap')
  expect(findGroup('xe-dap')).toBeUndefined()
})

it('đọc trang, tìm kiếm và sắp xếp, bỏ qua giá trị lạ', () => {
  expect(query('')).toEqual({
    page: 1,
    page_size: 20,
    q: undefined,
    sort_by: 'name',
    sort_dir: 'asc',
    station: undefined,
  })
  expect(query('page=0&sort_by=xoa&sort_dir=x').page).toBe(1)
  expect(query('page=3&q=  mỹ đình  &sort_by=free&sort_dir=desc')).toMatchObject({
    page: 3,
    q: 'mỹ đình',
    sort_by: 'free',
    sort_dir: 'desc',
  })
  expect(query('page=99999').page).toBe(1000)
})

it('số dòng mỗi trang nằm trên URL, đổi thì về trang đầu', () => {
  expect(query('').page_size).toBe(20)
  expect(query('page_size=50').page_size).toBe(50)
  expect(query('page_size=7').page_size).toBe(20)
  const current = query('page=3&page_size=50')
  expect(adminLink('car', current, { page_size: 100 })).toBe('/stations/car?page_size=100')
  expect(adminLink('car', current, { page: 4 })).toBe('/stations/car?page=4&page_size=50')
  const group = findGroup('car')
  expect(group && adminListQuery(group, current).page_size).toBe(50)
})

it('đổi bộ lọc thì về trang đầu, đổi trang thì giữ bộ lọc', () => {
  const current = query('page=3&q=abc')
  expect(adminLink('car', current, { q: 'xyz' })).toBe('/stations/car?q=xyz')
  expect(adminLink('car', current, { page: 4 })).toBe('/stations/car?page=4&q=abc')
  expect(adminLink('swap', query(''), {})).toBe('/stations/swap')
})

it('danh sách xin đúng nhóm của trang', () => {
  const group = findGroup('motorbike')
  expect(group && adminListQuery(group, query('page=2'))).toMatchObject({
    page: 2,
    page_size: 20,
    categories: ['charging_motorbike'],
  })
})
