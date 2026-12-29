import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import type { ScenarioQueryState } from '../model/adminQuery'
import type { Scenario } from '../model/types'
import { ScenarioTable } from './ScenarioTable'

const query: ScenarioQueryState = { page: 1, page_size: 20, sort_by: 'updated_at', sort_dir: 'desc' }

const scenario = (over: Partial<Scenario> = {}): Scenario => ({
  id: 's1',
  code: 'kb_mua',
  name: 'Ngày mưa',
  context_code: 'rain',
  context_name: 'Trời mưa',
  trip_count: 12000,
  vehicle_total: 750,
  ward_count: 3,
  event_count: 2,
  is_active: false,
  updated_at: '2026-12-28T03:00:00Z',
  ...over,
})

const render = (props: Partial<Parameters<typeof ScenarioTable>[0]> = {}) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <ScenarioTable
        query={query}
        rows={[scenario()]}
        total={1}
        empty="Chưa có kịch bản nào."
        onEdit={() => {}}
        onToggleActive={() => {}}
        onDelete={() => {}}
        {...props}
      />
    </MemoryRouter>,
  )

describe('ScenarioTable', () => {
  it('hiện mã, tên và bối cảnh của kịch bản', () => {
    const html = render()
    expect(html).toContain('Ngày mưa')
    expect(html).toContain('kb_mua')
    expect(html).toContain('Trời mưa')
  })

  it('cột số căn phải và cho chữ số đều bề ngang', () => {
    const html = render()
    expect(html).toContain('tabular-nums')
    // Số lớn hiện theo kiểu Việt Nam.
    expect(html).toContain('12.000')
  })

  // Nút thao tác chỉ có icon nên tên việc nằm ở aria-label.
  it('kịch bản đang tắt hiện nút Bật, đang bật hiện nút Tắt', () => {
    expect(render()).toContain('aria-label="Bật kịch bản"')
    expect(render({ rows: [scenario({ is_active: true })] })).toContain('aria-label="Tắt kịch bản"')
  })

  it('đang chạy thao tác ghi thì khóa nút của đúng dòng đó', () => {
    // Chỉ xét phần bảng, vì thanh phân trang cũng có nút bị khóa.
    const body = (html: string) => html.split('ant-pagination')[0]
    expect(body(render({ busyId: 's1' }))).toContain('disabled=""')
    expect(body(render({ busyId: 'khac' }))).not.toContain('disabled=""')
  })

  it('không có dòng nào thì hiện chữ trống', () => {
    expect(render({ rows: [], total: 0 })).toContain('Chưa có kịch bản nào.')
  })

  it('tên kịch bản là link mở hộp thoại chi tiết', () => {
    expect(render()).toContain('scenario=s1')
  })

  it('không phường nào thì ghi là cả Hà Nội', () => {
    expect(render({ rows: [scenario({ ward_count: 0 })] })).toContain('Cả Hà Nội')
  })

  it('tiêu đề cột sắp xếp được là link đổi chiều', () => {
    expect(render()).toContain('sort_by=name')
  })
})
