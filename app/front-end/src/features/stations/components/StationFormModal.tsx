import { useState, type FormEvent } from 'react'
import { Button } from '@/shared/ui/Button'
import { Modal } from '@/shared/ui/Modal'
import type { AdminGroup } from '../model/adminQuery'
import {
  toCreateBody,
  toUpdateBody,
  validate,
  type FormErrors,
  type StationForm,
} from '../model/stationForm'
import { statusLabel } from '../model/stationText'
import type { CreateStationBody, StationStatus, UpdateStationBody } from '../model/types'

type Props = {
  group: AdminGroup
  /** Có `id` là sửa trạm đó, không có là thêm trạm mới. */
  id?: string
  initial: StationForm
  busy: boolean
  onClose: () => void
  onCreate: (body: CreateStationBody) => void
  onUpdate: (id: string, body: UpdateStationBody) => void
}

const statuses: StationStatus[] = ['operational', 'maintenance', 'planned', 'closed']

function Field({
  label,
  error,
  children,
}: {
  label: string
  error?: string
  children: React.ReactNode
}) {
  return (
    <label className="grid gap-1">
      <span className="font-semibold text-ink-soft">{label}</span>
      {children}
      {error && <span className="text-sm font-medium text-danger">{error}</span>}
    </label>
  )
}

const inputClass =
  'min-h-9 rounded-lg border border-line-strong px-3 py-1.5 text-ink focus-visible:border-action'

/** Trang gắn `key` mới mỗi lần mở, nên state bên trong luôn bắt đầu từ `initial`. */
export function StationFormModal({ group, id, initial, busy, onClose, onCreate, onUpdate }: Props) {
  const [current, setForm] = useState(initial)
  const [errors, setErrors] = useState<FormErrors>({})
  const creating = id === undefined
  const set = (change: Partial<StationForm>) => setForm({ ...current, ...change })

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const found = validate(current, group, creating)
    setErrors(found)
    if (Object.keys(found).length > 0) return
    if (id === undefined) onCreate(toCreateBody(current, group))
    else onUpdate(id, toUpdateBody(current))
  }

  return (
    <Modal
      open
      title={creating ? `Thêm ${group.title.toLowerCase()}` : 'Sửa thông tin trạm'}
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose} disabled={busy}>
            Hủy
          </Button>
          <Button tone="primary" type="submit" form="station-form" disabled={busy}>
            {busy ? 'Đang lưu…' : 'Lưu'}
          </Button>
        </>
      }
    >
      <form id="station-form" onSubmit={submit} className="grid gap-3">
        <Field label="Tên trạm" error={errors.name}>
          <input
            className={inputClass}
            value={current.name}
            maxLength={100}
            onChange={(event) => set({ name: event.target.value })}
          />
        </Field>
        <Field label="Trạng thái">
          <select
            className={inputClass}
            value={current.status}
            onChange={(event) => set({ status: event.target.value as StationStatus })}
          >
            {statuses.map((status) => (
              <option key={status} value={status}>
                {statusLabel[status]}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Địa chỉ">
          <input
            className={inputClass}
            value={current.address}
            maxLength={200}
            onChange={(event) => set({ address: event.target.value })}
          />
        </Field>
        <Field label="Nhà vận hành">
          <input
            className={inputClass}
            value={current.operator}
            maxLength={100}
            onChange={(event) => set({ operator: event.target.value })}
          />
        </Field>
        <Field label="Giờ mở cửa">
          <input
            className={inputClass}
            value={current.opening_hours}
            maxLength={100}
            onChange={(event) => set({ opening_hours: event.target.value })}
          />
        </Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Vĩ độ" error={errors.lat}>
            <input
              className={inputClass}
              inputMode="decimal"
              value={current.lat}
              onChange={(event) => set({ lat: event.target.value })}
            />
          </Field>
          <Field label="Kinh độ" error={errors.lng}>
            <input
              className={inputClass}
              inputMode="decimal"
              value={current.lng}
              onChange={(event) => set({ lng: event.target.value })}
            />
          </Field>
        </div>
        {creating && (
          <fieldset className="grid gap-3 rounded-lg border border-line p-3">
            <legend className="px-1 font-semibold text-ink-soft">
              {group.kind === 'charging' ? 'Trụ sạc đầu tiên' : 'Tủ pin đầu tiên'}
            </legend>
            {group.kind === 'charging' ? (
              <div className="grid grid-cols-2 gap-3">
                <Field label="Công suất (kW)" error={errors.power_kw}>
                  <input
                    className={inputClass}
                    inputMode="decimal"
                    value={current.power_kw}
                    onChange={(event) => set({ power_kw: event.target.value })}
                  />
                </Field>
                <Field label="Số cổng" error={errors.port_count}>
                  <input
                    className={inputClass}
                    inputMode="numeric"
                    value={current.port_count}
                    onChange={(event) => set({ port_count: event.target.value })}
                  />
                </Field>
              </div>
            ) : (
              <div className="grid grid-cols-2 gap-3">
                <Field label="Số ngăn pin" error={errors.slot_count}>
                  <input
                    className={inputClass}
                    inputMode="numeric"
                    value={current.slot_count}
                    onChange={(event) => set({ slot_count: event.target.value })}
                  />
                </Field>
                <Field label="Loại pin" error={errors.battery_type}>
                  <input
                    className={inputClass}
                    value={current.battery_type}
                    maxLength={50}
                    onChange={(event) => set({ battery_type: event.target.value })}
                  />
                </Field>
              </div>
            )}
          </fieldset>
        )}
      </form>
    </Modal>
  )
}
