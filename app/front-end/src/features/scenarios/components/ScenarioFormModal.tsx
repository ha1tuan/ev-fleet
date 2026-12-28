import { useState, type FormEvent } from 'react'
import type { Category } from '@/features/categories'
import type { Ward } from '@/features/wards'
import { Button } from '@/shared/ui/Button'
import { Modal } from '@/shared/ui/Modal'
import { bodyOf, validateForm, type ScenarioForm } from '../model/scenarioForm'
import type { CreateScenarioBody, UpdateScenarioBody } from '../model/types'
import { WardPicker } from './WardPicker'

type Props = {
  /** Có `id` là sửa kịch bản đó, không có là thêm kịch bản mới. */
  id?: string
  initial: ScenarioForm
  contexts: Category[]
  vehicleTypes: Category[]
  wards: Ward[]
  busy: boolean
  onClose: () => void
  onCreate: (body: CreateScenarioBody) => void
  onUpdate: (id: string, body: UpdateScenarioBody) => void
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
export function ScenarioFormModal({
  id,
  initial,
  contexts,
  vehicleTypes,
  wards,
  busy,
  onClose,
  onCreate,
  onUpdate,
}: Props) {
  const [current, setForm] = useState(initial)
  const [error, setError] = useState<string | null>(null)
  const creating = id === undefined
  const set = (change: Partial<ScenarioForm>) => setForm({ ...current, ...change })

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const found = validateForm(current)
    setError(found)
    if (found) return
    const body = bodyOf(current)
    if (creating) onCreate(body)
    else onUpdate(id, body)
  }

  return (
    <Modal
      open
      title={creating ? 'Thêm kịch bản' : 'Sửa kịch bản'}
      onClose={onClose}
      footer={
        <>
          <Button tone="ghost" onClick={onClose} disabled={busy}>
            Hủy
          </Button>
          <Button tone="primary" type="submit" form="scenario-form" disabled={busy}>
            {busy ? 'Đang lưu…' : 'Lưu'}
          </Button>
        </>
      }
    >
      <form id="scenario-form" className="grid gap-4" onSubmit={submit} noValidate>
        {error && (
          <p role="alert" className="rounded-lg bg-hover px-3 py-2 font-medium text-danger">
            {error}
          </p>
        )}

        <div className="grid grid-cols-2 gap-3">
          <Field label="Mã" hint="Chữ thường, số và gạch dưới. Không đổi khi sửa tên.">
            <input
              value={current.code}
              onChange={(event) => set({ code: event.currentTarget.value })}
              className={inputClass}
            />
          </Field>
          <Field label="Tên kịch bản">
            <input
              value={current.name}
              onChange={(event) => set({ name: event.currentTarget.value })}
              className={inputClass}
            />
          </Field>
          <Field label="Bối cảnh">
            <select
              value={current.context_code}
              onChange={(event) => set({ context_code: event.currentTarget.value })}
              className={inputClass}
            >
              <option value="">— Chọn bối cảnh —</option>
              {contexts.map((context) => (
                <option key={context.code} value={context.code}>
                  {context.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Số cuốc cả ngày">
            <input
              inputMode="numeric"
              value={current.trip_count}
              onChange={(event) => set({ trip_count: event.currentTarget.value })}
              className={inputClass}
            />
          </Field>
        </div>

        <Field label="Mô tả">
          <textarea
            rows={2}
            value={current.description}
            onChange={(event) => set({ description: event.currentTarget.value })}
            className={inputClass}
          />
        </Field>

        <label className="flex items-center gap-2 font-semibold text-ink-soft">
          <input
            type="checkbox"
            checked={current.is_active}
            onChange={(event) => set({ is_active: event.currentTarget.checked })}
            className="size-4"
          />
          Bật kịch bản này
        </label>

        <fieldset className="grid gap-2">
          <legend className="font-semibold text-ink-soft">Số xe mỗi loại</legend>
          <p className="text-sm text-muted">Để trống hoặc 0 là không có loại xe đó.</p>
          <div className="grid gap-2">
            {vehicleTypes.map((type) => (
              <label key={type.code} className="flex items-center justify-between gap-3">
                <span className="text-body">{type.name}</span>
                <input
                  inputMode="numeric"
                  value={current.counts[type.code] ?? ''}
                  onChange={(event) =>
                    set({ counts: { ...current.counts, [type.code]: event.currentTarget.value } })
                  }
                  className={`${inputClass} w-32 text-right tabular-nums`}
                />
              </label>
            ))}
          </div>
        </fieldset>

        <fieldset className="grid gap-2">
          <legend className="font-semibold text-ink-soft">Vùng áp dụng</legend>
          <WardPicker
            wards={wards}
            selected={current.ward_ids}
            onChange={(ward_ids) => set({ ward_ids })}
            emptyMeans="Chưa chọn phường nào: kịch bản áp cho cả Hà Nội."
          />
        </fieldset>
      </form>
    </Modal>
  )
}
