import { describe, expect, it } from 'vitest'
import type { StationRef } from '@/features/stations'
import type { Vehicle } from '@/features/vehicles'
import { describeProposal, isOpen, joinProposals, openProposals, sortProposals } from './proposalRules'
import type { Proposal } from './types'

const now = Date.parse('2026-12-24T03:00:00Z')
const station = (id: string, name: string | null, kind: StationRef['kind']): StationRef => ({
  id, name, kind, lat: 21, lng: 105,
})
const charging = station('A', 'Trạm A', 'charging')
const swapPoint = station('B', 'Tủ B', 'swap')
const vehicle: Vehicle = {
  id: 'V', type: 'car', plate: '30H-111.22', battery_pct: 8, range_m: 24_000, activity: 'idle', lat: 21, lng: 105,
}
const reserve = (patch: Partial<Proposal> = {}) =>
  ({
    id: 'P', type: 'reserve', vehicle_id: 'V', to_station: charging, unit_label: '05', reason: '', source: 'ai',
    expires_at: '2026-12-24T03:05:00Z', status: 'pending', ...patch,
  }) as Proposal

describe('luật đề xuất', () => {
  it('khóa đề xuất đã quá hạn dù status vẫn là pending', () => {
    expect(isOpen(reserve(), now)).toBe(true)
    expect(isOpen(reserve({ expires_at: '2026-12-24T03:00:00Z' }), now)).toBe(false)
    expect(openProposals([reserve(), reserve({ status: 'approved' })], now)).toHaveLength(1)
  })
  it('giữ nguyên trạm đi kèm đề xuất, kể cả trạm chưa có tên', () => {
    const unnamed = station('X', null, 'charging')
    const [view] = joinProposals([reserve({ to_station: unnamed })], [vehicle])
    expect(view.to).toBe(unnamed)
    expect(view.from).toBeUndefined()
    expect(describeProposal(view).title).toContain('Trạm sạc chưa có tên')
  })
  it('xe không còn trong danh sách thì vẫn hiện đề xuất', () => {
    const [view] = joinProposals([reserve({ vehicle_id: 'X' })], [vehicle])
    expect(describeProposal(view).title).toContain('không rõ biển số')
  })
  it('xếp đề xuất sắp hết hạn lên đầu, đã xử lý xuống cuối', () => {
    const list = [
      reserve({ id: 'done', status: 'approved', expires_at: '2026-12-24T03:01:00Z' }),
      reserve({ id: 'late', expires_at: '2026-12-24T03:09:00Z' }),
      reserve({ id: 'soon', expires_at: '2026-12-24T03:02:00Z' }),
    ]
    const views = joinProposals(list, [vehicle])
    expect(sortProposals(views, now).map((v) => v.proposal.id)).toEqual(['soon', 'late', 'done'])
  })
  it('nút duyệt nói rõ việc sẽ làm', () => {
    const [charge] = joinProposals([reserve()], [vehicle])
    const [swap] = joinProposals([reserve({ to_station: swapPoint })], [vehicle])
    expect(describeProposal(charge)).toMatchObject({
      title: 'Đưa xe 30H-111.22 đến Trạm A, giữ trụ 05',
      approve: 'Duyệt và giữ trụ 05',
    })
    expect(describeProposal(swap).approve).toBe('Duyệt và giữ ngăn 05')
  })
})
