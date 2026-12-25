import { getJson } from '@/shared/api/client'
import type { CategoryPage, CategoryQuery } from '../model/types'

export const listCategories = (query: CategoryQuery, signal?: AbortSignal) =>
  getJson<CategoryPage>('/categories', { params: query, signal })
