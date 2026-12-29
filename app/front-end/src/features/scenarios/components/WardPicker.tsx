import type { Ward } from '@/features/wards'
import { formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'

type Props = {
  wards: Ward[]
  selected: string[]
  onChange: (ids: string[]) => void
  /** Chữ nói rõ bỏ trống nghĩa là gì. */
  emptyMeans: string
}

/** 126 phường đã tải sẵn, xếp bốn cột cho người dùng nhìn hết một lượt rồi tick. */
export function WardPicker({ wards, selected, onChange, emptyMeans }: Props) {
  const chosen = new Set(selected)
  const toggle = (id: string) =>
    onChange(chosen.has(id) ? selected.filter((item) => item !== id) : [...selected, id])

  return (
    <div className="grid gap-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm text-muted">
          {selected.length > 0 ? `Đã chọn ${formatNumber(selected.length)} phường.` : emptyMeans}
        </p>
        {selected.length > 0 && (
          <Button tone="ghost" onClick={() => onChange([])}>
            Bỏ chọn hết
          </Button>
        )}
      </div>
      {/* Không cuộn riêng ở đây: một khung cuộn lồng trong hộp thoại đang cuộn là khó dùng. */}
      <div className="grid grid-cols-3 gap-x-4 rounded-lg border border-line p-2 xl:grid-cols-4">
        {wards.map((ward) => (
          <label key={ward.id} className="flex items-center gap-2 py-0.5 text-sm text-body">
            <input
              type="checkbox"
              checked={chosen.has(ward.id)}
              onChange={() => toggle(ward.id)}
              className="size-4"
            />
            {ward.name}
          </label>
        ))}
      </div>
    </div>
  )
}
