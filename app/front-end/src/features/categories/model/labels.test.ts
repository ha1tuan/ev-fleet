import { expect, it } from 'vitest'
import { labelsByCode } from './labels'
import type { Category, CategoryPage } from './types'

const item = (code: string, name: string, is_active = true): Category => ({
  id: code,
  group_code: 'station_category',
  code,
  name,
  description: null,
  sort_order: 1,
  is_active,
})

const page = (items: Category[]): CategoryPage => ({ items, page: 1, page_size: 100, total: items.length })

it('đổi danh sách danh mục thành bảng tra nhãn theo mã', () => {
  expect(labelsByCode(page([item('swap', 'Điểm đổi pin')]))).toEqual({ swap: 'Điểm đổi pin' })
})

it('bỏ mục đã tắt và chịu được khi chưa có dữ liệu', () => {
  expect(labelsByCode(page([item('swap', 'Điểm đổi pin', false)]))).toEqual({})
  expect(labelsByCode(undefined)).toEqual({})
})
