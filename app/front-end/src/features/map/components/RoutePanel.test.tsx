import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import type { MapQuery } from '../model/mapQuery'
import type { RouteResponse } from '../model/routeTypes'
import type { RouteState } from '../model/useRoute'
import { RoutePanel } from './RoutePanel'

const query: MapQuery = { vehicle: 'car', start: '21.0285,105.8542', end: '21.0045,105.8430' }

const route: RouteResponse = {
  distance_m: 4542.868,
  duration_s: 316.716,
  vehicle: 'car',
  points: [
    { lat: 21.028501, lng: 105.853875 },
    { lat: 21.0045, lng: 105.843 },
  ],
  bounds: { min_lat: 21.003031, min_lng: 105.84123, max_lat: 21.02895, max_lng: 105.855969 },
}

const markup = (state: RouteState, q: MapQuery = query) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <RoutePanel query={q} state={state} />
    </MemoryRouter>,
  )

describe('bảng tìm đường', () => {
  it('chưa tìm thì chỉ có form, không có dòng kết quả', () => {
    const html = markup({ status: 'idle' }, { vehicle: 'car' })
    expect(html).toContain('Tìm đường')
    expect(html).not.toContain('phút')
    expect(html).not.toContain('tắc đường')
  })

  it('hiện quãng đường theo km và thời gian theo phút', () => {
    expect(markup({ status: 'done', route })).toContain('4,5 km · 5 phút · ô tô')
  })

  it('ghi rõ thời gian chưa tính tắc đường', () => {
    // Quyết định 3 ở mục 8 của thiết kế.
    expect(markup({ status: 'done', route })).toMatch(/chưa tính tắc đường/i)
  })

  it('đang tìm thì khóa nút, không cho bấm chồng', () => {
    expect(markup({ status: 'loading' })).toContain('disabled')
  })

  it('lỗi thì hiện câu tiếng Việt, không hiện mã kỹ thuật', () => {
    const html = markup({ status: 'error', message: 'Dịch vụ tìm đường đang không phản hồi. Thử lại sau.' })
    expect(html).toContain('Dịch vụ tìm đường đang không phản hồi')
    expect(html).not.toContain('ROUTE_ENGINE_UNAVAILABLE')
  })

  it('mở sẵn và ẩn hiện được, giữ aria-expanded', () => {
    expect(markup({ status: 'idle' })).toContain('aria-expanded="true"')
  })

  it('nền xuyên thấu như các bảng khác trên bản đồ', () => {
    expect(markup({ status: 'idle' })).toMatch(/class="[^"]*bg-white\/\d/)
  })

  it('hai điểm trùng nhau thì nói rõ lý do, không chỉ khóa nút', () => {
    const same = '21.0285,105.8542'
    const html = markup({ status: 'idle' }, { vehicle: 'car', start: same, end: same })
    expect(html).toMatch(/trùng nhau/i)
    expect(html).toContain('role="alert"')
  })

  it('điền sẵn tọa độ đang nằm trên URL', () => {
    expect(markup({ status: 'done', route })).toContain('21.0285,105.8542')
  })
})
