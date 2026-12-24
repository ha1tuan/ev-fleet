import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/shared/ui/Icon'
import { mapLink, type MapQuery } from '../model/mapQuery'

type SectionProps = { title: string; children: ReactNode }

export function DetailSection({ title, children }: SectionProps) {
  return (
    <section className="mt-6">
      <h3 className="mb-1.5 text-sm font-bold">{title}</h3>
      {children}
    </section>
  )
}

export function DetailFact({ label, children }: { label: ReactNode; children: ReactNode }) {
  return (
    <div className="flex items-center justify-between border-b border-line py-2">
      <dt className="flex items-center gap-2">{label}</dt>
      <dd className="font-semibold text-ink tabular-nums">{children}</dd>
    </div>
  )
}

/** Khung chi tiết có link quay lại danh sách, giữ nguyên bộ lọc. */
export function DetailPanel({ query, children }: { query: MapQuery; children: ReactNode }) {
  return (
    <div className="overflow-y-auto px-4 pt-4 pb-6">
      <Link to={mapLink(query, {})} className="mb-3.5 inline-flex items-center gap-1.5 font-semibold text-action">
        <Icon name="arrowLeft" />
        {query.tab === 'vehicles' ? 'Danh sách xe' : 'Danh sách trạm'}
      </Link>
      {children}
    </div>
  )
}
