import clsx from 'clsx'
import { Link } from 'react-router'
import { labelsByCode, type CategoryPage } from '@/features/categories'
import { ALL_CATEGORIES, stationCategories, type StationCategory } from '@/features/stations'
import type { Result } from '@/shared/api/result'
import { useResult } from '@/shared/lib/useResult'
import { listStationCategories } from '../model/loader'
import { mapLink, type MapQuery } from '../model/mapQuery'

type Props = { query: MapQuery; categories?: Promise<Result<CategoryPage>> }

/** Bật, tắt một nhóm; link giữ nguyên phần còn lại của bộ lọc. */
const toggle = (chosen: StationCategory[], key: StationCategory) =>
  chosen.includes(key) ? chosen.filter((c) => c !== key) : ALL_CATEGORIES.filter((c) => c === key || chosen.includes(c))

export function CategoryFilter({ query, categories }: Props) {
  const chosen = query.categories
  // Nhãn lấy từ bảng danh mục; chưa tải xong hoặc API lỗi thì dùng nhãn dự phòng trong mã.
  const { data, error, retry } = useResult('categories', categories, listStationCategories)
  const labels = labelsByCode(data)

  return (
    <div role="group" aria-label="Nhóm trạm" className="flex flex-wrap items-center gap-1.5">
      {stationCategories.map(({ key, label }) => {
        const active = chosen.includes(key)
        return (
          <Link
            key={key}
            to={mapLink(query, { categories: toggle(chosen, key) })}
            replace
            aria-pressed={active}
            className={clsx(
              'rounded-3xl border px-3 py-1 text-sm font-semibold',
              active ? 'border-action bg-tint text-action' : 'border-line-strong text-muted hover:bg-hover',
            )}
          >
            {labels[key] ?? label}
          </Link>
        )
      })}
      {error && (
        <button type="button" onClick={retry} className="text-xs font-semibold text-muted underline">
          Tải lại tên nhóm
        </button>
      )}
    </div>
  )
}
