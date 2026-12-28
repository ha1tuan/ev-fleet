import { useMemo, useState } from 'react'
import type { Ward } from '@/features/wards'
import { formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'

type Props = {
  wards: Ward[]
  selected: string[]
  onChange: (ids: string[]) => void
  /** Chữ dưới ô tìm, nói rõ bỏ trống nghĩa là gì. */
  emptyMeans: string
}

/** Bỏ dấu để gõ "ba dinh" cũng tìm ra "Phường Ba Đình". */
const plain = (text: string) =>
  text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/gi, 'd')
    .toLowerCase()

/** 126 phường đã tải sẵn nên lọc ngay tại chỗ, không gọi lại API mỗi lần gõ. */
export function WardPicker({ wards, selected, onChange, emptyMeans }: Props) {
  const [search, setSearch] = useState('')

  const shown = useMemo(() => {
    const needle = plain(search.trim())
    return needle ? wards.filter((ward) => plain(ward.name).includes(needle)) : wards
  }, [wards, search])

  const chosen = new Set(selected)
  const toggle = (id: string) =>
    onChange(chosen.has(id) ? selected.filter((item) => item !== id) : [...selected, id])

  return (
    <div className="grid gap-2">
      <div className="flex flex-wrap items-center gap-2">
        <label className="sr-only" htmlFor="ward-search">
          Tìm phường
        </label>
        <input
          id="ward-search"
          value={search}
          onChange={(event) => setSearch(event.currentTarget.value)}
          placeholder="Tìm phường"
          className="min-h-9 w-56 rounded-lg border border-line-strong px-3 py-1.5 text-ink"
        />
        {selected.length > 0 && (
          <Button tone="ghost" onClick={() => onChange([])}>
            Bỏ chọn hết
          </Button>
        )}
      </div>
      <p className="text-sm text-muted">
        {selected.length > 0
          ? `Đã chọn ${formatNumber(selected.length)} phường.`
          : emptyMeans}
      </p>
      <div className="grid max-h-56 grid-cols-2 gap-x-4 overflow-y-auto rounded-lg border border-line p-2">
        {shown.length === 0 ? (
          <p className="text-sm text-muted">Không có phường nào khớp.</p>
        ) : (
          shown.map((ward) => (
            <label key={ward.id} className="flex items-center gap-2 py-0.5 text-sm text-body">
              <input
                type="checkbox"
                checked={chosen.has(ward.id)}
                onChange={() => toggle(ward.id)}
                className="size-4"
              />
              {ward.name}
            </label>
          ))
        )}
      </div>
    </div>
  )
}
