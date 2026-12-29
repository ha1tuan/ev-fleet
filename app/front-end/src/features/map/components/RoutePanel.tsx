import { Input, Select } from 'antd'
import clsx from 'clsx'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { Button } from '@/shared/ui/Button'
import { Icon } from '@/shared/ui/Icon'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { routeSummary } from '../model/routeFormat'
import { draftOf, fieldsOf, syncDraft, type RouteFields } from '../model/routeDraft'
import { routeIssueOf, routeRequestOf, type RouteIssue } from '../model/routeRequest'
import { routeVehicleLabel, routeVehicles, type RouteVehicle } from '../model/routeTypes'
import type { RouteState } from '../model/useRoute'
import { panelClass } from './panelClass'

/** Ô đang chờ tọa độ từ cú bấm lên bản đồ. */
export type PickTarget = 'start' | 'end'

type Props = {
  query: MapQuery
  state: RouteState
  /** Ô đang được chọn, do trang giữ để `FleetMap` biết bấm bản đồ thì điền vào đâu. */
  picking?: PickTarget
  onPicking?: (target: PickTarget) => void
}

const PANEL_ID = 'route-panel'
const PLACEHOLDER = '21.0285,105.8542'

const ISSUE_MESSAGE: Record<RouteIssue, string> = {
  'same-point': 'Điểm đi và điểm đến đang trùng nhau. Chọn hai điểm khác nhau.',
}

const vehicleOptions = routeVehicles.map((vehicle) => ({ value: vehicle, label: routeVehicleLabel[vehicle] }))

/** Góc dưới bên trái: bộ lọc ở trên trái, lớp bản đồ trên phải, chú giải dưới phải. */
const cardClass = clsx(panelClass, 'absolute bottom-2 left-2 md:bottom-4 md:left-4')

export function RoutePanel({ query, state, picking, onPicking }: Props) {
  const navigate = useNavigate()
  const [open, setOpen] = useState(true)
  const [draft, setDraft] = useState(() => draftOf(fieldsOf(query)))

  // URL là nguồn sự thật: bấm lên bản đồ ghi thẳng vào URL, ô nhập phải theo. Chỉnh lúc render
  // chứ không trong effect, nếu không mỗi lần đổi URL lại tốn một vòng render thừa.
  const synced = syncDraft(draft, fieldsOf(query))
  if (synced !== draft) setDraft(synced)

  const { start, end, vehicle } = synced.typed
  const setTyped = (next: Partial<RouteFields>) => setDraft({ ...synced, typed: { ...synced.typed, ...next } })
  const asQuery: MapQuery = { ...query, start: start || undefined, end: end || undefined, vehicle }
  const ready = Boolean(routeRequestOf(asQuery))
  const issue = routeIssueOf(asQuery)

  if (!open)
    return (
      <button
        type="button"
        aria-expanded={false}
        aria-controls={PANEL_ID}
        onClick={() => setOpen(true)}
        className={clsx(cardClass, 'inline-flex h-10 items-center gap-2 px-3 font-semibold text-ink-soft hover:bg-white')}
      >
        <Icon name="branch" />
        Tìm đường
      </button>
    )

  return (
    <form
      id={PANEL_ID}
      className={clsx(cardClass, 'grid w-64 gap-2 p-3')}
      onSubmit={(event) => {
        event.preventDefault()
        navigate(mapLink(query, { start: start || undefined, end: end || undefined, vehicle }), { replace: true })
      }}
    >
      <div className="flex items-center gap-2">
        <p className="flex-1 text-sm font-semibold text-ink">Tìm đường</p>
        <button
          type="button"
          aria-expanded
          aria-controls={PANEL_ID}
          onClick={() => setOpen(false)}
          className="grid size-7 place-items-center rounded-lg text-muted hover:bg-hover hover:text-ink"
        >
          <Icon name="close" />
          <span className="sr-only">Ẩn bảng tìm đường</span>
        </button>
      </div>
      <label className="grid gap-1 text-xs/4.5 font-semibold text-ink-soft">
        Điểm đi
        <Input
          value={start}
          placeholder={PLACEHOLDER}
          onChange={(event) => setTyped({ start: event.target.value })}
          onFocus={() => onPicking?.('start')}
          className={clsx(picking === 'start' && 'border-action!')}
        />
      </label>
      <label className="grid gap-1 text-xs/4.5 font-semibold text-ink-soft">
        Điểm đến
        <Input
          value={end}
          placeholder={PLACEHOLDER}
          onChange={(event) => setTyped({ end: event.target.value })}
          onFocus={() => onPicking?.('end')}
          className={clsx(picking === 'end' && 'border-action!')}
        />
      </label>
      <label className="grid gap-1 text-xs/4.5 font-semibold text-ink-soft">
        Loại xe
        <Select
          value={vehicle}
          options={vehicleOptions}
          onChange={(next: RouteVehicle) => setTyped({ vehicle: next })}
        />
      </label>
      <Button tone="primary" type="submit" disabled={!ready || state.status === 'loading'}>
        {state.status === 'loading' ? 'Đang tìm' : 'Tìm đường'}
      </Button>
      <p className="text-xs/4.5 text-muted">Bấm lên bản đồ để điền ô đang chọn.</p>
      {issue && (
        <p role="alert" className="text-xs/4.5 text-danger">
          {ISSUE_MESSAGE[issue]}
        </p>
      )}
      {state.status === 'error' && state.message && (
        <p role="alert" className="text-xs/4.5 text-danger">
          {state.message}
        </p>
      )}
      {state.status === 'done' && state.route && (
        <div className="grid gap-0.5 border-t border-line pt-2">
          <p className="text-sm font-semibold text-ink">{routeSummary(state.route)}</p>
          <p className="text-xs/4.5 text-muted">Thời gian khi đường thông thoáng, chưa tính tắc đường.</p>
        </div>
      )}
    </form>
  )
}
