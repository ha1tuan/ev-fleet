/** Một mục trong danh mục dùng chung, lấy từ `GET /categories`. */
export type Category = {
  id: string
  group_code: string
  code: string
  name: string
  description: string | null
  sort_order: number
  is_active: boolean
}

export type CategoryPage = { items: Category[]; page: number; page_size: number; total: number }

export type CategoryQuery = {
  page?: number
  page_size?: number
  search?: string
  sort_by?: 'sort_order' | 'name' | 'code'
  sort_dir?: 'asc' | 'desc'
  group?: string
}
