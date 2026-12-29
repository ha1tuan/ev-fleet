import { Checkbox, Col, Row } from 'antd'
import type { Ward } from '@/features/wards'
import { formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'

type Props = {
  wards: Ward[]
  /** Do `Form.Item` truyền vào. Mảng rỗng nghĩa là cả vùng, không phải "chưa chọn xong". */
  value?: string[]
  onChange?: (ids: string[]) => void
  /** Chữ nói rõ bỏ trống nghĩa là gì. */
  emptyMeans: string
}

/** 126 phường đã tải sẵn, xếp bốn cột cho người dùng nhìn hết một lượt rồi tick. */
export function WardPicker({ wards, value = [], onChange, emptyMeans }: Props) {
  return (
    <div className="grid gap-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm text-muted">
          {value.length > 0 ? `Đã chọn ${formatNumber(value.length)} phường.` : emptyMeans}
        </p>
        {value.length > 0 && (
          <Button tone="ghost" onClick={() => onChange?.([])}>
            Bỏ chọn hết
          </Button>
        )}
      </div>
      {/* Không cuộn riêng ở đây: một khung cuộn lồng trong hộp thoại đang cuộn là khó dùng. */}
      <Checkbox.Group
        value={value}
        onChange={(ids) => onChange?.(ids as string[])}
        className="w-full rounded-lg border border-line p-2"
      >
        <Row gutter={[8, 4]} className="w-full">
          {wards.map((ward) => (
            <Col span={6} key={ward.id}>
              <Checkbox value={ward.id}>{ward.name}</Checkbox>
            </Col>
          ))}
        </Row>
      </Checkbox.Group>
    </div>
  )
}
