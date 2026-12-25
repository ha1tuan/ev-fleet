import clsx from 'clsx'
import { Link } from 'react-router'
import { ALL_CATEGORIES, stationCategories, type StationCategory } from '@/features/stations'
import { mapLink, type MapQuery } from '../model/mapQuery'

type Props = { query: MapQuery }

/** Bật, tắt một nhóm; link giữ nguyên phần còn lại của bộ lọc. */
const toggle = (categories: StationCategory[], key: StationCategory) =>
  categories.includes(key) ? categories.filter((c) => c !== key) : ALL_CATEGORIES.filter((c) => c === key || categories.includes(c))

export function CategoryFilter({ query }: Props) {
  const { categories } = query
  return (
    <div role="group" aria-label="Nhóm trạm" className="flex flex-wrap gap-1.5">
      {stationCategories.map(({ key, label }) => {
        const active = categories.includes(key)
        return (
          <Link
            key={key}
            to={mapLink(query, { categories: toggle(categories, key) })}
            replace
            aria-pressed={active}
            className={clsx(
              'rounded-3xl border px-3 py-1 text-sm font-semibold',
              active ? 'border-action bg-tint text-action' : 'border-line-strong text-muted hover:bg-hover',
            )}
          >
            {label}
          </Link>
        )
      })}
    </div>
  )
}
