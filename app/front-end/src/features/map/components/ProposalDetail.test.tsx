import { renderToStaticMarkup } from 'react-dom/server'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { expect, test } from 'vitest'
import type { ProposalView } from '@/features/proposals'
import type { StationDetail } from '@/features/stations'
import { ApiError } from '@/shared/api/errors'
import type { Loadable } from '@/shared/lib/useResult'
import { ToastProvider } from '@/shared/ui/Toast'
import { readMapQuery } from '../model/mapQuery'
import { ProposalDetail } from './ProposalDetail'

const to = { id: 's1', name: 'Trạm A', kind: 'charging' as const, lat: 21, lng: 105.8 }
const view: ProposalView = {
  proposal: {
    id: 'P1',
    type: 'reserve',
    vehicle_id: 'v1',
    to_station: to,
    unit_label: '03',
    reason: 'Xe gần hết pin.',
    source: 'ai',
    status: 'pending',
    expires_at: '2099-01-01T00:00:00Z',
  } as ProposalView['proposal'],
  to,
}
const station: StationDetail = {
  ...to,
  status: 'operational',
  address: 'Số 1 Lê Phụng Hiểu',
  operator: 'Green SM',
  opening_hours: '24/7',
  free: 7,
  charging: 3,
  car_chargers: 5,
  motorbike_chargers: 0,
  power_kw_min: 30,
  power_kw_max: 30,
  power_estimated: false,
  ports_total: 10,
  ports_out_of_service: 0,
  batteries_total: null,
  simulated: true,
  simulated_at: '2026-12-25T02:40:00Z',
}
const error = new ApiError(0, 'NETWORK')

// ProposalActions dùng useFetcher nên cần data router.
const render = (detail: Partial<Loadable<StationDetail>>) => {
  const page = (
    <ToastProvider>
      <ProposalDetail
        view={view}
        detail={{ data: undefined, loadedAt: undefined, error: undefined, loading: false, retry: () => {}, ...detail }}
        open
        query={readMapQuery(new URLSearchParams('proposal=P1'))}
      />
    </ToastProvider>
  )
  return renderToStaticMarkup(<RouterProvider router={createMemoryRouter([{ path: '/', element: page }])} />)
}

test('đang tải trạm đến thì báo đang tải và vẫn hiện tên trạm', () => {
  const html = render({ loading: true })
  expect(html).toContain('Đang tải số chỗ của trạm')
  expect(html).toContain('Trạm A')
})

test('không tải được trạm đến thì báo lỗi, có nút thử lại và vẫn hiện tên trạm', () => {
  const html = render({ error })
  expect(html).toContain('Không tải được dữ liệu trạm')
  expect(html).toContain('Thử lại')
  expect(html).toContain('Trạm A')
})

test('tải lại lỗi thì giữ số cũ và cho biết giờ của số đó', () => {
  const html = render({ data: station, error })
  expect(html).toContain('đang hiện số lúc 09:40')
  expect(html).toContain('7 cổng trống')
})

test('tải được thì không báo lỗi', () => {
  const html = render({ data: station })
  expect(html).not.toContain('Thử lại')
  expect(html).toContain('Số mô phỏng')
})
