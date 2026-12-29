import { expect, it } from 'vitest'
import { readScenarioQuery, scenarioLink, scenarioListQuery } from './adminQuery'

const query = (search: string) => readScenarioQuery(new URLSearchParams(search))

it('trang không hợp lệ về 1, trang quá lớn bị chặn', () => {
  expect(query('page=abc').page).toBe(1)
  expect(query('page=0').page).toBe(1)
  expect(query('page=-3').page).toBe(1)
  expect(query('page=999999').page).toBe(1000)
  expect(query('page=3').page).toBe(3)
})

it('đổi bộ lọc thì về trang đầu, đổi trang thì giữ nguyên bộ lọc', () => {
  const current = query('page=3&q=abc&context=rain')
  expect(scenarioLink(current, { q: 'xyz' })).toBe('/scenarios?q=xyz&context=rain')
  expect(scenarioLink(current, { page: 4 })).toBe('/scenarios?page=4&q=abc&context=rain')
})

it('giá trị mặc định không nằm trên URL', () => {
  expect(scenarioLink(query(''), {})).toBe('/scenarios')
  expect(scenarioLink(query(''), { sort_by: 'updated_at', sort_dir: 'desc' })).toBe('/scenarios')
  expect(scenarioLink(query(''), { sort_by: 'name', sort_dir: 'asc' })).toBe('/scenarios?sort_by=name&sort_dir=asc')
})

it('active đọc được cả true, false và bỏ trống', () => {
  expect(query('').active).toBeUndefined()
  expect(query('active=true').active).toBe(true)
  expect(query('active=false').active).toBe(false)
  expect(query('active=co').active).toBeUndefined()
  expect(scenarioLink(query(''), { active: false })).toBe('/scenarios?active=false')
})

it('kịch bản đang mở nằm trên URL', () => {
  const id = '00000000-0000-0000-0000-000000000001'
  expect(query(`scenario=${id}`).scenario).toBe(id)
  expect(scenarioLink(query(''), { scenario: id })).toBe(`/scenarios?scenario=${id}`)
  // Mở hộp thoại chi tiết không phải đổi bộ lọc nên không được nhảy về trang đầu.
  expect(scenarioLink(query('page=2'), { scenario: id })).toBe(`/scenarios?page=2&scenario=${id}`)
})

it('tham số gửi cho API dùng tên của hợp đồng', () => {
  expect(scenarioListQuery(query('page=2&q=mưa&context=rain&active=true'))).toEqual({
    page: 2,
    page_size: 20,
    search: 'mưa',
    sort_by: 'updated_at',
    sort_dir: 'desc',
    context_code: 'rain',
    is_active: true,
  })
  expect(scenarioListQuery(query(''))).toMatchObject({ search: undefined, context_code: undefined, is_active: undefined })
})

it('số dòng mỗi trang nằm trên URL, đổi thì về trang đầu', () => {
  const read = (search: string) => readScenarioQuery(new URLSearchParams(search))
  expect(read('').page_size).toBe(20)
  expect(read('page_size=100').page_size).toBe(100)
  expect(read('page_size=7').page_size).toBe(20)
  const current = read('page=3&page_size=50')
  expect(scenarioLink(current, { page_size: 10 })).toBe('/scenarios?page_size=10')
  expect(scenarioLink(current, { page: 4 })).toBe('/scenarios?page=4&page_size=50')
  expect(scenarioListQuery(current).page_size).toBe(50)
})
