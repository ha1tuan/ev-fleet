import { useState } from 'react'
import { Link, useLoaderData, useNavigate, useRouteLoaderData, useSearchParams } from 'react-router'
import { ApiError } from '@/shared/api/errors'
import { formatNumber } from '@/shared/lib/format'
import { useResult } from '@/shared/lib/useResult'
import { Button, buttonClass } from '@/shared/ui/Button'
import { Icon } from '@/shared/ui/Icon'
import { LoadError } from '@/shared/ui/LoadError'
import { useToast } from '@/shared/ui/Toast'
import {
  createStation,
  deleteStation,
  getStation,
  listStations,
  setStationStatus,
  updateStation,
} from '../api/stations'
import { adminLink, adminListQuery, PAGE_SIZE } from '../model/adminQuery'
import type { LayoutData } from '@/app/layoutLoader'
import type { AdminData } from '../model/loader'
import { emptyForm, formOf, type StationForm } from '../model/stationForm'
import { stationName } from '../model/stationText'
import type { CreateStationBody, StationListItem, UpdateStationBody } from '../model/types'
import { StationDetailModal } from './StationDetailModal'
import { StationFormModal } from './StationFormModal'
import { StationTable } from './StationTable'

/** Mỗi lần mở form là một lượt riêng, để state trong form bắt đầu lại từ đầu. */
type Editing = { turn: number; id?: string; form: StationForm }

export function StationAdminPage() {
  const { group, query, page, detail } = useLoaderData<AdminData>()
  // Chưa có đăng nhập thật, nên xóa mềm ghi tên tài khoản đang dùng ở thanh bên.
  const account = useRouteLoaderData<LayoutData>('root')?.account
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const toast = useToast()
  const [editing, setEditing] = useState<Editing | null>(null)
  const [busyId, setBusyId] = useState<string>()
  const [turn, setTurn] = useState(0)

  const listKey = `${group.key}|${params.toString()}`
  const list = useResult(listKey, page, (signal) => listStations(adminListQuery(group, query), signal))
  const station = useResult(query.station ?? '', detail, (signal) =>
    getStation(query.station ?? '', signal),
  )

  const go = (change: Parameters<typeof adminLink>[2]) =>
    navigate(adminLink(group.key, query, change))

  /** Ghi xong thì tải lại danh sách, vì API ghi chỉ trả về id. */
  async function run(id: string, work: () => Promise<unknown>, done: string) {
    setBusyId(id)
    try {
      await work()
      toast(done)
      setEditing(null)
      list.retry()
      if (query.station) station.retry()
    } catch (error) {
      const api = error instanceof ApiError ? error : undefined
      toast(api ? `Không lưu được (${api.code})` : 'Không lưu được, thử lại sau')
    } finally {
      setBusyId(undefined)
    }
  }

  /** Mở form: mỗi lượt một `turn` để state trong form bắt đầu lại từ giá trị mới. */
  const open = (next: Omit<Editing, 'turn'>) => {
    setTurn(turn + 1)
    setEditing({ ...next, turn: turn + 1 })
  }

  const onCreate = (body: CreateStationBody) => run('new', () => createStation(body), 'Đã thêm trạm')
  const onUpdate = (id: string, body: UpdateStationBody) =>
    run(id, () => updateStation(id, body), 'Đã lưu thay đổi')

  const onToggleStatus = (item: StationListItem) => {
    const next = item.status === 'operational' ? 'closed' : 'operational'
    void run(
      item.id,
      () => setStationStatus(item.id, next),
      next === 'closed' ? 'Đã đóng trạm' : 'Đã mở lại trạm',
    )
  }

  const onDelete = (item: StationListItem) => {
    if (!window.confirm(`Xóa ${stationName(item)}? Trạm sẽ không còn hiện trong danh sách.`)) return
    void run(item.id, () => deleteStation(item.id, account?.name ?? 'Người vận hành'), 'Đã xóa trạm')
  }

  /** Form sửa cần đủ trường nên phải đọc chi tiết trước; không dùng `run` vì `run` đóng form. */
  async function onEdit(item: StationListItem) {
    setBusyId(item.id)
    try {
      const found = await getStation(item.id)
      open({ id: item.id, form: formOf(found) })
    } catch {
      toast('Không mở được form sửa, thử lại sau')
    } finally {
      setBusyId(undefined)
    }
  }

  const total = list.data?.total ?? 0
  const lastPage = Math.max(1, Math.ceil(total / PAGE_SIZE))
  const rows = list.data?.items ?? []

  return (
    <section className="grid content-start gap-4 p-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-ink">{group.title}</h1>
          <p className="text-muted">
            {list.data ? `${formatNumber(total)} trạm` : 'Đang tải…'} · số chỗ trống là số mô phỏng
          </p>
        </div>
        <div className="flex items-center gap-2">
          <div className="flex rounded-lg border border-line-strong p-0.5" role="group" aria-label="Kiểu xem">
            <span className="rounded-md bg-tint px-3 py-1 font-semibold text-action" aria-current="page">
              Bảng
            </span>
            <Link
              to={`/map?tab=stations&cat=${group.category}`}
              className="rounded-md px-3 py-1 font-semibold text-ink-soft hover:bg-hover"
            >
              Bản đồ
            </Link>
          </div>
          <Button
            tone="primary"
            onClick={() => open({ form: emptyForm() })}
          >
            <Icon name="plus" />
            Thêm trạm
          </Button>
        </div>
      </header>

      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault()
          const value = new FormData(event.currentTarget).get('q')
          go({ q: typeof value === 'string' ? value.trim() || undefined : undefined })
        }}
      >
        <label className="sr-only" htmlFor="station-search">
          Tìm theo tên hoặc địa chỉ
        </label>
        <input
          id="station-search"
          name="q"
          defaultValue={query.q ?? ''}
          placeholder="Tìm theo tên hoặc địa chỉ"
          className="min-h-9 w-72 rounded-lg border border-line-strong px-3 py-1.5 text-ink"
        />
        <Button type="submit">Tìm</Button>
        {query.q && (
          <Link to={adminLink(group.key, query, { q: undefined })} className={buttonClass('ghost')}>
            Xóa tìm kiếm
          </Link>
        )}
      </form>

      {list.error && <LoadError error={list.error} retry={list.retry} loading={list.loading} />}
      {!list.data ? (
        list.loading && <p className="text-muted">Đang tải danh sách…</p>
      ) : rows.length === 0 ? (
        <p className="rounded-lg border border-line p-6 text-center text-muted">
          {query.q ? 'Không có trạm nào khớp với từ khóa.' : 'Chưa có trạm nào trong nhóm này.'}
        </p>
      ) : (
        <>
          <div className="overflow-x-auto rounded-lg border border-line">
            <StationTable
              group={group}
              query={query}
              rows={rows}
              busyId={busyId}
              onEdit={(item) => void onEdit(item)}
              onToggleStatus={onToggleStatus}
              onDelete={onDelete}
            />
          </div>
          <nav className="flex items-center justify-end gap-2" aria-label="Phân trang">
            <span className="text-muted">
              Trang {query.page} / {lastPage}
            </span>
            {query.page > 1 && (
              <Link to={adminLink(group.key, query, { page: query.page - 1 })} className={buttonClass()}>
                Trang trước
              </Link>
            )}
            {query.page < lastPage && (
              <Link to={adminLink(group.key, query, { page: query.page + 1 })} className={buttonClass()}>
                Trang sau
              </Link>
            )}
          </nav>
        </>
      )}

      <StationDetailModal
        open={query.station !== undefined}
        detail={station}
        onClose={() => go({ station: undefined })}
      />
      {editing && (
        <StationFormModal
          key={editing.turn}
          group={group}
          id={editing.id}
          initial={editing.form}
          busy={busyId !== undefined}
          onClose={() => setEditing(null)}
          onCreate={onCreate}
          onUpdate={onUpdate}
        />
      )}
    </section>
  )
}
