import { useState, type FormEvent } from 'react'
import { listStations, stationName as nameOf } from '@/features/stations'
import type { Ward } from '@/features/wards'
import { Button } from '@/shared/ui/Button'
import { Modal } from '@/shared/ui/Modal'
import {
  eventBodyOf,
  fieldsFor,
  validateEventForm,
  type ScenarioEventForm,
} from '../model/eventForm'
import type { Category } from '@/features/categories'
import type { CreateScenarioEventBody, UpdateScenarioEventBody } from '../model/types'
import { WardPicker } from './WardPicker'

type Props = {
  /** Có `id` là sửa sự kiện đó, không có là thêm sự kiện mới. */
  id?: string
  initial: ScenarioEventForm
  /** Tên trạm đang chọn, để không phải gọi API chỉ để hiện một cái tên. */
  stationName?: string
  eventTypes: Category[]
  wards: Ward[]
  busy: boolean
  onClose: () => void
  onCreate: (body: CreateScenarioEventBody) => void
  onUpdate: (id: string, body: UpdateScenarioEventBody) => void
}

const inputClass =
  'min-h-9 rounded-lg border border-line-strong px-3 py-1.5 text-ink focus-visible:border-action'

function Field({ label, hint, children }: { label: string; hint?: string; children: React.ReactNode }) {
  return (
    <label className="grid gap-1">
      <span className="font-semibold text-ink-soft">{label}</span>
      {children}
      {hint && <span className="text-sm text-muted">{hint}</span>}
    </label>
  )
}

/** Trang gắn `key` mới mỗi lần mở, nên state bên trong luôn bắt đầu từ `initial`. */
export function ScenarioEventFormModal({
  id,
  initial,
  stationName,
  eventTypes,
  wards,
  busy,
  onClose,
  onCreate,
  onUpdate,
}: Props) {
  const [current, setForm] = useState(initial)
  const [error, setError] = useState<string | null>(null)
  const creating = id === undefined
  const set = (change: Partial<ScenarioEventForm>) => setForm({ ...current, ...change })
  const fields = fieldsFor(current.event_type_code)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const found = validateEventForm(current)
    setError(found)
    if (found) return
    const body = eventBodyOf(current)
    if (creating) onCreate(body)
    else onUpdate(id, body)
  }

  return (
    <Modal
      open
      title={creating ? 'Thêm sự kiện' : 'Sửa sự kiện'}
      onClose={onClose}
      footer={
        <>
          <Button tone="ghost" onClick={onClose} disabled={busy}>
            Hủy
          </Button>
          <Button tone="primary" type="submit" form="scenario-event-form" disabled={busy}>
            {busy ? 'Đang lưu…' : 'Lưu'}
          </Button>
        </>
      }
    >
      <form id="scenario-event-form" className="grid gap-4" onSubmit={submit} noValidate>
        {error && (
          <p role="alert" className="rounded-lg bg-hover px-3 py-2 font-medium text-danger">
            {error}
          </p>
        )}

        <div className="grid grid-cols-2 gap-3">
          <Field label="Loại sự kiện">
            <select
              value={current.event_type_code}
              onChange={(event) => set({ event_type_code: event.currentTarget.value })}
              className={inputClass}
            >
              <option value="">— Chọn loại —</option>
              {eventTypes.map((type) => (
                <option key={type.code} value={type.code}>
                  {type.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Tên sự kiện" hint="Để trống cũng được.">
            <input
              value={current.name}
              onChange={(event) => set({ name: event.currentTarget.value })}
              className={inputClass}
            />
          </Field>
          <Field label="Bắt đầu" hint="Giờ Hà Nội trong ngày mô phỏng.">
            <input
              type="time"
              value={current.starts_at}
              onChange={(event) => set({ starts_at: event.currentTarget.value })}
              className={inputClass}
            />
          </Field>
          <Field label="Kết thúc" hint="Qua nửa đêm thì tách thành hai sự kiện.">
            <input
              type="time"
              value={current.ends_at}
              onChange={(event) => set({ ends_at: event.currentTarget.value })}
              className={inputClass}
            />
          </Field>
        </div>

        {fields.station && (
          <StationPicker
            stationId={current.station_id}
            stationName={stationName}
            onPick={(station_id) => set({ station_id })}
          />
        )}

        {fields.magnitude && (
          <Field label="Hệ số nhân" hint="Ví dụ 2 là nhu cầu gấp đôi bình thường.">
            <input
              inputMode="decimal"
              value={current.magnitude}
              onChange={(event) => set({ magnitude: event.currentTarget.value })}
              className={`${inputClass} w-32 text-right tabular-nums`}
            />
          </Field>
        )}

        {fields.wards && (
          <fieldset className="grid gap-2">
            <legend className="font-semibold text-ink-soft">Phường bị ảnh hưởng</legend>
            <WardPicker
              wards={wards}
              selected={current.ward_ids}
              onChange={(ward_ids) => set({ ward_ids })}
              emptyMeans="Chưa chọn phường nào: sự kiện áp cho cả vùng của kịch bản."
            />
          </fieldset>
        )}

        <label className="flex items-center gap-2 font-semibold text-ink-soft">
          <input
            type="checkbox"
            checked={current.is_active}
            onChange={(event) => set({ is_active: event.currentTarget.checked })}
            className="size-4"
          />
          Bật sự kiện này
        </label>
      </form>
    </Modal>
  )
}

/** Trạm nhiều nên không tải hết: gõ chữ rồi bấm tìm, backend trả về tối đa 20 trạm. */
function StationPicker({
  stationId,
  stationName,
  onPick,
}: {
  stationId: string
  stationName?: string
  onPick: (id: string) => void
}) {
  const [search, setSearch] = useState('')
  const [found, setFound] = useState<{ id: string; name: string }[]>([])
  const [state, setState] = useState<'idle' | 'loading' | 'error'>('idle')

  async function run() {
    setState('loading')
    try {
      const page = await listStations({ search: search.trim() || undefined, page_size: 20 })
      setFound(page.items.map((station) => ({ id: station.id, name: nameOf(station) })))
      setState('idle')
    } catch {
      setState('error')
    }
  }

  // Trạm đang chọn có thể không nằm trong kết quả tìm, nên phải thêm vào danh sách chọn.
  const options = found.some((station) => station.id === stationId)
    ? found
    : stationId
      ? [{ id: stationId, name: stationName ?? 'Trạm đang chọn' }, ...found]
      : found

  return (
    <fieldset className="grid gap-2">
      <legend className="font-semibold text-ink-soft">Trạm bị ảnh hưởng</legend>
      <div className="flex flex-wrap items-center gap-2">
        <label className="sr-only" htmlFor="event-station-search">
          Tìm trạm theo tên
        </label>
        <input
          id="event-station-search"
          value={search}
          onChange={(event) => setSearch(event.currentTarget.value)}
          placeholder="Tìm trạm theo tên"
          className={`${inputClass} w-56`}
        />
        <Button onClick={() => void run()} disabled={state === 'loading'}>
          {state === 'loading' ? 'Đang tìm…' : 'Tìm trạm'}
        </Button>
      </div>
      {state === 'error' && (
        <p role="alert" className="text-sm text-danger">
          Không tìm được trạm, thử lại sau.
        </p>
      )}
      <select
        aria-label="Trạm bị ảnh hưởng"
        value={stationId}
        onChange={(event) => onPick(event.currentTarget.value)}
        className={inputClass}
      >
        <option value="">— Chọn trạm —</option>
        {options.map((station) => (
          <option key={station.id} value={station.id}>
            {station.name}
          </option>
        ))}
      </select>
      {options.length === 0 && state === 'idle' && (
        <p className="text-sm text-muted">Gõ tên trạm rồi bấm Tìm trạm.</p>
      )}
    </fieldset>
  )
}
