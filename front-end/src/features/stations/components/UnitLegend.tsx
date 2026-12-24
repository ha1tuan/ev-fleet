import type { UnitStatus } from '../model/types'
import { UnitCells } from './UnitCells'

const entries: [UnitStatus, string][] = [
  ['charging', 'Đang sạc'],
  ['reserved', 'Đã giữ'],
  ['free', 'Trống hoặc pin sẵn sàng'],
  ['fault', 'Hỏng'],
]

export function UnitLegend() {
  return (
    <ul className="flex flex-wrap gap-x-4 gap-y-1 text-xs/4.5">
      {entries.map(([status, label]) => (
        <li key={status} className="inline-flex items-center gap-1.5">
          <UnitCells units={[status]} />
          {label}
        </li>
      ))}
    </ul>
  )
}
