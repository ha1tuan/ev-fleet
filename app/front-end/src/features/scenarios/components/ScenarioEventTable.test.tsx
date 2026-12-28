import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import type { ScenarioEvent } from '../model/types'
import { ScenarioEventTable } from './ScenarioEventTable'

const event = (over: Partial<ScenarioEvent> = {}): ScenarioEvent => ({
  id: 'e1',
  scenario_id: 's1',
  event_type_code: 'demand_surge',
  event_type_name: 'Nhu cầu đột biến',
  name: 'Tan ca',
  starts_at: '17:00:00',
  ends_at: '19:00:00',
  station_id: null,
  station_name: null,
  magnitude: 2,
  ward_count: 3,
  is_active: true,
  ...over,
})

const render = (props: Partial<Parameters<typeof ScenarioEventTable>[0]> = {}) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <ScenarioEventTable
        rows={[event()]}
        total={1}
        empty="Kịch bản này chưa có sự kiện nào."
        onEdit={() => {}}
        onDelete={() => {}}
        {...props}
      />
    </MemoryRouter>,
  )

describe('ScenarioEventTable', () => {
  it('hiện khung giờ, loại, mục tiêu và hệ số', () => {
    const html = render()
    expect(html).toContain('17:00 – 19:00')
    expect(html).toContain('Nhu cầu đột biến')
    expect(html).toContain('3 phường, hệ số 2')
    expect(html).toContain('Tan ca')
  })

  it('sự kiện trạm hỏng hiện tên trạm làm mục tiêu', () => {
    const html = render({
      rows: [event({ event_type_code: 'station_down', station_name: 'Trạm A', magnitude: null, ward_count: 0 })],
    })
    expect(html).toContain('Trạm A')
  })

  it('sự kiện đang tắt hiện khác sự kiện đang bật', () => {
    expect(render()).toContain('Đang bật')
    expect(render({ rows: [event({ is_active: false })] })).toContain('Đang tắt')
  })

  it('sự kiện chưa đặt tên vẫn có chữ thay thế', () => {
    expect(render({ rows: [event({ name: null })] })).toContain('Chưa đặt tên')
  })

  it('không có dòng nào thì hiện chữ trống', () => {
    expect(render({ rows: [], total: 0 })).toContain('Kịch bản này chưa có sự kiện nào.')
  })
})
