import { useState } from 'react'
import type { Category } from '@/features/categories'
import type { Ward } from '@/features/wards'
import { ApiError } from '@/shared/api/errors'
import { formatDate, formatNumber } from '@/shared/lib/format'
import { Button } from '@/shared/ui/Button'
import { Icon } from '@/shared/ui/Icon'
import { LoadError } from '@/shared/ui/LoadError'
import { Modal } from '@/shared/ui/Modal'
import { useToast } from '@/shared/ui/Toast'
import {
  createScenarioEvent,
  deleteScenarioEvent,
  getScenarioEvent,
  updateScenarioEvent,
} from '../api/scenarioEvents'
import {
  emptyEventForm,
  eventFormOf,
  type ScenarioEventForm,
} from '../model/eventForm'
import type {
  CreateScenarioEventBody,
  ScenarioDetail,
  ScenarioEvent,
  UpdateScenarioEventBody,
} from '../model/types'
import { ScenarioEventFormModal } from './ScenarioEventFormModal'
import { ScenarioEventTable } from './ScenarioEventTable'

/** Mỗi lần mở form là một lượt riêng, để state trong form bắt đầu lại từ đầu. */
type Editing = { turn: number; id?: string; form: ScenarioEventForm; stationName?: string }

type Props = {
  scenarioId: string
  detail?: ScenarioDetail
  detailError?: ApiError
  detailLoading: boolean
  onRetryDetail: () => void
  events: ScenarioEvent[]
  eventsTotal: number
  eventsError?: ApiError
  eventsLoading: boolean
  onRetryEvents: () => void
  eventTypes: Category[]
  wards: Ward[]
  onClose: () => void
  /** Sự kiện đổi thì số sự kiện ngoài bảng kịch bản cũng đổi theo. */
  onChanged: () => void
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="grid gap-0.5">
      <dt className="text-sm text-muted">{label}</dt>
      <dd className="text-body">{children}</dd>
    </div>
  )
}

export function ScenarioDetailModal({
  scenarioId,
  detail,
  detailError,
  detailLoading,
  onRetryDetail,
  events,
  eventsTotal,
  eventsError,
  eventsLoading,
  onRetryEvents,
  eventTypes,
  wards,
  onClose,
  onChanged,
}: Props) {
  const toast = useToast()
  const [busyId, setBusyId] = useState<string>()
  /** Sự kiện đang chờ xác nhận xóa. Hỏi ngay trong hộp thoại, không mở hộp thoại thứ hai. */
  const [removing, setRemoving] = useState<ScenarioEvent | null>(null)
  const [editing, setEditing] = useState<Editing | null>(null)
  const [turn, setTurn] = useState(0)

  const wardNames = new Map(wards.map((ward) => [ward.id, ward.name]))

  /** Ghi xong thì tải lại, vì API ghi chỉ trả về id. */
  async function run(id: string, work: () => Promise<unknown>, done: string) {
    setBusyId(id)
    try {
      await work()
      toast(done)
      setEditing(null)
      onRetryEvents()
      onChanged()
    } catch (error) {
      const api = error instanceof ApiError ? error : undefined
      toast(api ? `Không lưu được (${api.code})` : 'Không lưu được, thử lại sau', 'error')
    } finally {
      setBusyId(undefined)
    }
  }

  const open = (next: Omit<Editing, 'turn'>) => {
    setTurn(turn + 1)
    setEditing({ ...next, turn: turn + 1 })
  }

  const onCreate = (body: CreateScenarioEventBody) =>
    void run('new', () => createScenarioEvent(body), 'Đã thêm sự kiện')
  const onUpdate = (id: string, body: UpdateScenarioEventBody) =>
    void run(id, () => updateScenarioEvent(id, body), 'Đã lưu thay đổi')

  /** Form sửa cần đủ trường nên phải đọc chi tiết trước; không dùng `run` vì `run` đóng form. */
  async function onEdit(item: ScenarioEvent) {
    setBusyId(item.id)
    try {
      open({
        id: item.id,
        form: eventFormOf(await getScenarioEvent(item.id)),
        stationName: item.station_name ?? undefined,
      })
    } catch {
      toast('Không mở được form sửa, thử lại sau', 'error')
    } finally {
      setBusyId(undefined)
    }
  }

  const onConfirmDelete = () => {
    if (!removing) return
    const item = removing
    setRemoving(null)
    void run(item.id, () => deleteScenarioEvent(item.id), 'Đã xóa sự kiện')
  }

  return (
    <>
      <Modal
        open={editing === null}
        title={detail ? detail.name : 'Chi tiết kịch bản'}
        onClose={onClose}
        footer={
          <Button tone="ghost" onClick={onClose}>
            Đóng
          </Button>
        }
      >
        <div className="grid gap-5">
          {detailError !== undefined && (
            <LoadError error={detailError} retry={onRetryDetail} loading={detailLoading} />
          )}

          {!detail ? (
            detailLoading && <p className="text-muted">Đang tải chi tiết…</p>
          ) : (
            <>
              <dl className="grid grid-cols-2 gap-3">
                <Row label="Mã">
                  <code className="text-sm">{detail.code}</code>
                </Row>
                <Row label="Bối cảnh">{detail.context_name}</Row>
                <Row label="Số cuốc cả ngày">
                  <span className="tabular-nums">{formatNumber(detail.trip_count)}</span>
                </Row>
                <Row label="Trạng thái">{detail.is_active ? 'Đang bật' : 'Đang tắt'}</Row>
                <Row label="Cập nhật">{formatDate(detail.updated_at)}</Row>
                <Row label="Tạo lúc">{formatDate(detail.created_at)}</Row>
              </dl>

              {detail.description && <p className="text-body">{detail.description}</p>}

              <section className="grid gap-2">
                <h3 className="font-semibold text-ink-soft">Số xe mỗi loại</h3>
                {detail.vehicle_counts.length === 0 ? (
                  <p className="text-sm text-muted">Chưa khai số xe nào.</p>
                ) : (
                  <ul className="grid gap-1">
                    {detail.vehicle_counts.map((count) => (
                      <li
                        key={count.vehicle_type_code}
                        className="flex justify-between gap-3 text-body"
                      >
                        <span>{count.vehicle_type_name}</span>
                        <span className="tabular-nums">{formatNumber(count.vehicle_count)}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              <section className="grid gap-2">
                <h3 className="font-semibold text-ink-soft">Vùng áp dụng</h3>
                <p className="text-body">
                  {/* Không chọn phường nào nghĩa là kịch bản áp cho cả thành phố. */}
                  {detail.ward_ids.length === 0
                    ? 'Cả Hà Nội'
                    : detail.ward_ids
                        .map((id) => wardNames.get(id) ?? id)
                        .sort((a, b) => a.localeCompare(b, 'vi'))
                        .join(', ')}
                </p>
              </section>
            </>
          )}

          <section className="grid gap-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="font-semibold text-ink-soft">
                Sự kiện trong ngày{' '}
                <span className="font-normal text-muted">({formatNumber(eventsTotal)})</span>
              </h3>
              <Button onClick={() => open({ form: emptyEventForm(scenarioId) })}>
                <Icon name="plus" />
                Thêm sự kiện
              </Button>
            </div>

            {eventsError !== undefined && (
              <LoadError error={eventsError} retry={onRetryEvents} loading={eventsLoading} />
            )}

            {removing && (
              <div
                role="alert"
                className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-hover px-3 py-2"
              >
                <p className="text-body">
                  Xóa sự kiện <strong className="text-ink">{removing.name ?? 'chưa đặt tên'}</strong>
                  ? Không khôi phục lại được.
                </p>
                <span className="flex gap-1">
                  <Button tone="ghost" onClick={() => setRemoving(null)}>
                    Hủy
                  </Button>
                  <Button tone="primary" className="bg-danger" onClick={onConfirmDelete}>
                    Xóa sự kiện
                  </Button>
                </span>
              </div>
            )}

            <div className="overflow-x-auto">
              <ScenarioEventTable
                rows={events}
                total={eventsTotal}
                busyId={busyId}
                empty={eventsLoading ? 'Đang tải sự kiện…' : 'Kịch bản này chưa có sự kiện nào.'}
                onEdit={(item) => void onEdit(item)}
                onDelete={setRemoving}
              />
            </div>
          </section>
        </div>
      </Modal>

      {/* Form sự kiện thay chỗ hộp thoại chi tiết: hai <dialog> lồng nhau thì phím Esc khó đoán. */}
      {editing && (
        <ScenarioEventFormModal
          key={editing.turn}
          id={editing.id}
          initial={editing.form}
          stationName={editing.stationName}
          eventTypes={eventTypes}
          wards={wards}
          busy={busyId !== undefined}
          onClose={() => setEditing(null)}
          onCreate={onCreate}
          onUpdate={onUpdate}
        />
      )}
    </>
  )
}
