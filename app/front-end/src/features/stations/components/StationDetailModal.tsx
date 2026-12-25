import { formatClock, formatDate } from '@/shared/lib/format'
import type { Loadable } from '@/shared/lib/useResult'
import { LoadError } from '@/shared/ui/LoadError'
import { Modal } from '@/shared/ui/Modal'
import { kindLabel, stationName, statusLabel } from '../model/stationText'
import type { StationDetail } from '../model/types'

type Props = {
  open: boolean
  detail: Loadable<StationDetail>
  onClose: () => void
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="grid grid-cols-[10rem_1fr] gap-2 border-b border-line py-2 last:border-0">
      <dt className="text-muted">{label}</dt>
      <dd className="font-medium text-ink">{value}</dd>
    </div>
  )
}

const number = (value: number | null) => (value === null ? '—' : String(value))

function power({ power_kw_min, power_kw_max, power_estimated }: StationDetail) {
  if (power_kw_min === null || power_kw_max === null) return '—'
  const range = power_kw_min === power_kw_max ? `${power_kw_min} kW` : `${power_kw_min}–${power_kw_max} kW`
  return power_estimated ? `${range} (ước lượng)` : range
}

export function StationDetailModal({ open, detail, onClose }: Props) {
  const station = detail.data
  return (
    <Modal open={open} title={station ? stationName(station) : 'Chi tiết trạm'} onClose={onClose}>
      {detail.error && <LoadError error={detail.error} retry={detail.retry} loading={detail.loading} />}
      {!station ? (
        detail.loading && <p className="text-muted">Đang tải…</p>
      ) : (
        <dl>
          <Row label="Loại trạm" value={kindLabel[station.kind]} />
          <Row label="Trạng thái" value={statusLabel[station.status]} />
          <Row label="Địa chỉ" value={station.address ?? '—'} />
          <Row label="Nhà vận hành" value={station.operator ?? '—'} />
          <Row label="Giờ mở cửa" value={station.opening_hours ?? '—'} />
          <Row label="Tọa độ" value={`${station.lat.toFixed(5)}, ${station.lng.toFixed(5)}`} />
          {station.kind === 'charging' ? (
            <>
              <Row label="Trụ xe ô tô" value={number(station.car_chargers)} />
              <Row label="Trụ xe máy" value={number(station.motorbike_chargers)} />
              <Row label="Công suất" value={power(station)} />
              <Row label="Tổng số cổng" value={number(station.ports_total)} />
              <Row label="Cổng đang hỏng" value={number(station.ports_out_of_service)} />
              <Row label="Cổng trống" value={`${station.free} (số mô phỏng)`} />
            </>
          ) : (
            <>
              <Row label="Tổng số pin" value={number(station.batteries_total)} />
              <Row label="Pin sẵn sàng" value={`${station.free} (số mô phỏng)`} />
            </>
          )}
          <Row label="Đang sạc" value={`${station.charging} (số mô phỏng)`} />
          <Row
            label="Số mô phỏng lúc"
            value={`${formatClock(station.simulated_at)} ${formatDate(station.simulated_at)}`}
          />
        </dl>
      )}
    </Modal>
  )
}
