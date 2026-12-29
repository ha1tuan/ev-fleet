import { expect, it } from 'vitest'
import { DEFAULT_PAGE_SIZE, PAGE_SIZES, readPageSize } from './pageSize'

it('chỉ nhận số dòng có trong danh sách, còn lại về mặc định', () => {
  expect(readPageSize('50')).toBe(50)
  expect(readPageSize('100')).toBe(100)
  expect(readPageSize(null)).toBe(DEFAULT_PAGE_SIZE)
  expect(readPageSize('')).toBe(DEFAULT_PAGE_SIZE)
  expect(readPageSize('30')).toBe(DEFAULT_PAGE_SIZE)
  expect(readPageSize('1000000')).toBe(DEFAULT_PAGE_SIZE)
  expect(readPageSize('abc')).toBe(DEFAULT_PAGE_SIZE)
})

it('mặc định phải nằm trong danh sách, nếu không ô chọn hiện giá trị lạ', () => {
  expect(PAGE_SIZES).toContain(DEFAULT_PAGE_SIZE)
})
