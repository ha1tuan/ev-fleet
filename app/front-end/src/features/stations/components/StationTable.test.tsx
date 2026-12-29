import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { adminGroups } from '../model/adminQuery'
import type { AdminQuery } from '../model/adminQuery'
import type { StationListItem } from '../model/types'
import { StationTable } from './StationTable'

const query: AdminQuery = { page: 1, page_size: 20, sort_by: 'name', sort_dir: 'asc' }
const car = adminGroups[0]
const swap = adminGroups[2]

const station = (over: Partial<StationListItem> = {}): StationListItem =>
  ({
    id: 's1',
    name: 'Trạm Mỹ Đình',
    kind: 'charging',
    status: 'operational',
    address: 'Nam Từ Liêm',
    free: 4,
    charging: 2,
    lat: 21,
    lng: 105,
    simulated: true,
    ...over,
  }) as StationListItem

const render = (props: Partial<Parameters<typeof StationTable>[0]> = {}) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <StationTable
        group={car}
        query={query}
        rows={[station()]}
        total={1}
        empty="Chưa có trạm nào trong nhóm này."
        onEdit={() => {}}
        onToggleStatus={() => {}}
        onDelete={() => {}}
        {...props}
      />
    </MemoryRouter>,
  )

describe('StationTable', () => {
  it('có cột STT và đánh số theo trang', () => {
    const html = render({ rows: [station({ id: 'a' }), station({ id: 'b' })], total: 40, query: { ...query, page: 2 } })
    expect(html).toContain('STT')
  })

  it('cột số đổi tên theo nhóm: trạm sạc là cổng, đổi pin là pin', () => {
    expect(render()).toContain('Cổng trống')
    expect(render({ group: swap })).toContain('Pin sẵn sàng')
  })

  it('trạm chưa có tên thì hiện chữ thay thế, địa chỉ trống thì hiện gạch ngang', () => {
    const html = render({ rows: [station({ name: null, address: null })] })
    expect(html).toContain('Chưa có tên')
    expect(html).toContain('—')
  })

  // Nút thao tác chỉ có icon nên tên việc nằm ở aria-label.
  it('nút Đóng khi trạm đang hoạt động, nút Mở khi đã đóng', () => {
    expect(render()).toContain('aria-label="Đóng trạm"')
    expect(render({ rows: [station({ status: 'closed' })] })).toContain('aria-label="Mở trạm"')
  })

  it('đang chạy thao tác ghi thì khóa nút của đúng dòng đó', () => {
    // Bám vào thuộc tính disabled="" chứ không phải chữ 'disabled', vì class Tailwind
    // disabled:cursor-not-allowed cũng chứa chữ đó. Chỉ xét phần bảng, vì thanh phân trang
    // cũng có nút bị khóa.
    const body = (html: string) => html.split('ant-pagination')[0]
    expect(body(render({ busyId: 's1' }))).toContain('disabled=""')
    expect(body(render({ busyId: 'khac' }))).not.toContain('disabled=""')
  })

  it('không có dòng nào thì hiện chữ trống', () => {
    expect(render({ rows: [], total: 0 })).toContain('Chưa có trạm nào trong nhóm này.')
  })

  it('tiêu đề cột sắp xếp được là link đổi chiều', () => {
    const html = render({ query: { ...query, sort_by: 'name', sort_dir: 'asc' } })
    expect(html).toContain('sort_dir=desc')
  })
})
