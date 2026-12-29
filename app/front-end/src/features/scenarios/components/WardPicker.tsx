import { Select } from 'antd'
import type { Ward } from '@/features/wards'
import { formatNumber } from '@/shared/lib/format'
import { wardMatches } from '../model/wardSearch'

type Props = {
  wards: Ward[]
  /** Do `Form.Item` truyền vào. Mảng rỗng nghĩa là cả vùng, không phải "chưa chọn xong". */
  value?: string[]
  onChange?: (ids: string[]) => void
  /** Chữ nói rõ bỏ trống nghĩa là gì. */
  emptyMeans: string
}

/** Chọn nhiều phường trong một ô: gõ để lọc, bỏ trống là cả vùng. */
export function WardPicker({ wards, value = [], onChange, emptyMeans }: Props) {
  return (
    <div className="grid gap-1">
      <Select
        mode="multiple"
        allowClear
        value={value}
        onChange={(ids: string[]) => onChange?.(ids)}
        placeholder="Gõ tên phường để tìm, bỏ trống là chọn cả vùng"
        maxTagCount="responsive"
        options={wards.map((ward) => ({ value: ward.id, label: ward.name }))}
        filterOption={(input, option) => wardMatches(String(option?.label ?? ''), input)}
        className="w-full!"
      />
      <p className="text-sm text-muted">
        {value.length > 0 ? `Đã chọn ${formatNumber(value.length)} phường.` : emptyMeans}
      </p>
    </div>
  )
}
