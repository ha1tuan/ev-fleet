import { useState } from 'react'
import { Link, useLoaderData, useNavigate, useSearchParams } from 'react-router'
import { GROUP_PAGE_SIZE, labelsByCode, listCategories } from '@/features/categories'
import { ApiError } from '@/shared/api/errors'
import { formatNumber } from '@/shared/lib/format'
import { useResult } from '@/shared/lib/useResult'
import { Button, buttonClass } from '@/shared/ui/Button'
import { LoadError } from '@/shared/ui/LoadError'
import { Modal } from '@/shared/ui/Modal'
import { useToast } from '@/shared/ui/Toast'
import { listWards } from '@/features/wards'
import { Icon } from '@/shared/ui/Icon'
import {
  createScenario,
  deleteScenario,
  getScenario,
  listScenarios,
  setScenarioActive,
  updateScenario,
} from '../api/scenarios'
import { scenarioLink, scenarioListQuery } from '../model/adminQuery'
import type { ScenarioAdminData } from '../model/loader'
import { emptyForm, formOf, type ScenarioForm } from '../model/scenarioForm'
import type { CreateScenarioBody, Scenario, UpdateScenarioBody } from '../model/types'
import { listScenarioEvents } from '../api/scenarioEvents'
import { EVENT_PAGE_SIZE } from './ScenarioEventTable'
import { ScenarioDetailModal } from './ScenarioDetailModal'
import { ScenarioFormModal } from './ScenarioFormModal'
import { ScenarioTable } from './ScenarioTable'

/** Mỗi lần mở form là một lượt riêng, để state trong form bắt đầu lại từ đầu. */
type Editing = { turn: number; id?: string; form: ScenarioForm }

export function ScenarioAdminPage() {
  const { query, page, wards, contexts, vehicleTypes, eventTypes, detail, events } =
    useLoaderData<ScenarioAdminData>()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const toast = useToast()
  const [busyId, setBusyId] = useState<string>()
  /** Kịch bản đang chờ xác nhận xóa. */
  const [removing, setRemoving] = useState<Scenario | null>(null)
  const [editing, setEditing] = useState<Editing | null>(null)
  const [turn, setTurn] = useState(0)

  const list = useResult(params.toString(), page, (signal) =>
    listScenarios(scenarioListQuery(query), signal),
  )
  const contextList = useResult('scenario_context', contexts, (signal) =>
    listCategories({ group: 'scenario_context', page_size: GROUP_PAGE_SIZE }, signal),
  )
  const contextLabels = labelsByCode(contextList.data)
  const vehicleTypeList = useResult('vehicle_type', vehicleTypes, (signal) =>
    listCategories({ group: 'vehicle_type', page_size: GROUP_PAGE_SIZE }, signal),
  )
  const eventTypeList = useResult('scenario_event_type', eventTypes, (signal) =>
    listCategories({ group: 'scenario_event_type', page_size: GROUP_PAGE_SIZE }, signal),
  )
  const wardList = useResult('wards', wards, (signal) => listWards(signal))

  /** Chi tiết và sự kiện chỉ có khi URL đang mở một kịch bản; khóa theo id để đổi kịch bản là tải lại. */
  const openId = query.scenario
  const detailResult = useResult(openId ?? '', detail, (signal) =>
    getScenario(openId ?? '', signal),
  )
  const eventResult = useResult(openId ?? '', events, (signal) =>
    listScenarioEvents(
      { scenario_id: openId ?? '', page: 1, page_size: EVENT_PAGE_SIZE },
      signal,
    ),
  )

  const go = (change: Parameters<typeof scenarioLink>[1]) => navigate(scenarioLink(query, change))

  /** Ghi xong thì tải lại danh sách, vì API ghi chỉ trả về id. */
  async function run(id: string, work: () => Promise<unknown>, done: string) {
    setBusyId(id)
    try {
      await work()
      toast(done)
      setEditing(null)
      list.retry()
    } catch (error) {
      const api = error instanceof ApiError ? error : undefined
      toast(api ? `Không lưu được (${api.code})` : 'Không lưu được, thử lại sau', 'error')
    } finally {
      setBusyId(undefined)
    }
  }

  const onToggleActive = (item: Scenario) =>
    void run(
      item.id,
      () => setScenarioActive(item.id, !item.is_active),
      item.is_active ? 'Đã tắt kịch bản' : 'Đã bật kịch bản',
    )

  /** Mở form: mỗi lượt một `turn` để state trong form bắt đầu lại từ giá trị mới. */
  const open = (next: Omit<Editing, 'turn'>) => {
    setTurn(turn + 1)
    setEditing({ ...next, turn: turn + 1 })
  }

  const onCreate = (body: CreateScenarioBody) =>
    run('new', () => createScenario(body), 'Đã thêm kịch bản')
  const onUpdate = (id: string, body: UpdateScenarioBody) =>
    run(id, () => updateScenario(id, body), 'Đã lưu thay đổi')

  /** Form sửa cần đủ trường nên phải đọc chi tiết trước; không dùng `run` vì `run` đóng form. */
  async function onEdit(item: Scenario) {
    setBusyId(item.id)
    try {
      open({ id: item.id, form: formOf(await getScenario(item.id)) })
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
    void run(item.id, () => deleteScenario(item.id), 'Đã xóa kịch bản')
  }

  const total = list.data?.total ?? 0
  const rows = list.data?.items ?? []
  const filtering = Boolean(query.q || query.context || query.active !== undefined)
  const empty = filtering ? 'Không có kịch bản nào khớp bộ lọc.' : 'Chưa có kịch bản nào.'

  return (
    <section className="flex h-full min-h-0 flex-col gap-4 p-6">
      <header className="flex flex-none flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-ink">Kịch bản mô phỏng</h1>
          <p className="text-muted">
            {list.data ? `${formatNumber(total)} kịch bản` : 'Đang tải…'} · mỗi kịch bản là một ngày
            mô phỏng
          </p>
        </div>
        <Button tone="primary" onClick={() => open({ form: emptyForm() })}>
          <Icon name="plus" />
          Thêm kịch bản
        </Button>
      </header>

      <div className="flex flex-none flex-wrap items-end gap-2">
        <form
          className="flex gap-2"
          onSubmit={(event) => {
            event.preventDefault()
            const value = new FormData(event.currentTarget).get('q')
            go({ q: typeof value === 'string' ? value.trim() || undefined : undefined })
          }}
        >
          <label className="sr-only" htmlFor="scenario-search">
            Tìm theo mã hoặc tên kịch bản
          </label>
          <input
            id="scenario-search"
            name="q"
            defaultValue={query.q ?? ''}
            placeholder="Tìm theo mã hoặc tên"
            className="min-h-9 w-72 rounded-lg border border-line-strong px-3 py-1.5 text-ink"
          />
          <Button type="submit">Tìm</Button>
        </form>

        <div className="grid gap-1">
          <label className="text-sm text-muted" htmlFor="scenario-context">
            Bối cảnh
          </label>
          <select
            id="scenario-context"
            value={query.context ?? ''}
            onChange={(event) => go({ context: event.currentTarget.value || undefined })}
            className="min-h-9 rounded-lg border border-line-strong px-2 py-1.5 text-ink"
          >
            <option value="">Mọi bối cảnh</option>
            {Object.entries(contextLabels).map(([code, label]) => (
              <option key={code} value={code}>
                {label}
              </option>
            ))}
          </select>
        </div>

        <div className="grid gap-1">
          <label className="text-sm text-muted" htmlFor="scenario-active">
            Trạng thái
          </label>
          <select
            id="scenario-active"
            value={query.active === undefined ? '' : String(query.active)}
            onChange={(event) =>
              go({ active: event.currentTarget.value === '' ? undefined : event.currentTarget.value === 'true' })
            }
            className="min-h-9 rounded-lg border border-line-strong px-2 py-1.5 text-ink"
          >
            <option value="">Bật và tắt</option>
            <option value="true">Đang bật</option>
            <option value="false">Đang tắt</option>
          </select>
        </div>

        {filtering && (
          <Link
            to={scenarioLink(query, { q: undefined, context: undefined, active: undefined })}
            className={buttonClass('ghost')}
          >
            Xóa bộ lọc
          </Link>
        )}
      </div>

      {list.error && <LoadError error={list.error} retry={list.retry} loading={list.loading} />}
      {!list.data ? (
        list.loading && <p className="text-muted">Đang tải danh sách…</p>
      ) : (
        <div className="flex min-h-0 flex-1 flex-col rounded-lg border border-line p-1">
          <ScenarioTable
            query={query}
            rows={rows}
            total={total}
            busyId={busyId}
            empty={empty}
            onEdit={(item) => void onEdit(item)}
            onToggleActive={onToggleActive}
            onDelete={setRemoving}
          />
        </div>
      )}

      {openId && editing === null && (
        <ScenarioDetailModal
          scenarioId={openId}
          detail={detailResult.data}
          detailError={detailResult.error}
          detailLoading={detailResult.loading}
          onRetryDetail={detailResult.retry}
          events={eventResult.data?.items ?? []}
          eventsTotal={eventResult.data?.total ?? 0}
          eventsError={eventResult.error}
          eventsLoading={eventResult.loading}
          onRetryEvents={eventResult.retry}
          eventTypes={eventTypeList.data?.items ?? []}
          wards={wardList.data?.items ?? []}
          onClose={() => go({ scenario: undefined })}
          onChanged={() => list.retry()}
        />
      )}

      {editing && (
        <ScenarioFormModal
          key={editing.turn}
          id={editing.id}
          initial={editing.form}
          contexts={contextList.data?.items ?? []}
          vehicleTypes={vehicleTypeList.data?.items ?? []}
          wards={wardList.data?.items ?? []}
          busy={busyId !== undefined}
          onClose={() => setEditing(null)}
          onCreate={onCreate}
          onUpdate={onUpdate}
        />
      )}

      {/* Xóa cứng, không khôi phục được, nên hỏi lại và nói rõ mất những gì. */}
      <Modal
        open={removing !== null}
        size="sm"
        title="Xóa kịch bản"
        onClose={() => setRemoving(null)}
        footer={
          <>
            <Button tone="ghost" onClick={() => setRemoving(null)}>
              Hủy
            </Button>
            <Button tone="primary" className="bg-danger" onClick={onConfirmDelete}>
              Xóa kịch bản
            </Button>
          </>
        }
      >
        {removing && (
          <p className="text-body">
            Xóa <strong className="text-ink">{removing.name}</strong> (<code>{removing.code}</code>)?
            {removing.event_count > 0
              ? ` ${formatNumber(removing.event_count)} sự kiện của kịch bản này cũng mất theo.`
              : ' Kịch bản này chưa có sự kiện nào.'}{' '}
            Không khôi phục lại được.
          </p>
        )}
      </Modal>
    </section>
  )
}
