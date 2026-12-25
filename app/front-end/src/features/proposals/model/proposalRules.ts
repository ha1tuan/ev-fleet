import { stationName } from '@/features/stations'
import type { Vehicle } from '@/features/vehicles'
import type { Proposal, ProposalView } from './types'

/** `status` có thể vẫn là pending dù đã quá hạn, nên phải tự so với giờ hiện tại. */
export const isOpen = (proposal: Proposal, now: number) =>
  proposal.status === 'pending' && now < Date.parse(proposal.expires_at)

export const openProposals = (proposals: Proposal[], now: number) => proposals.filter((p) => isOpen(p, now))

/** Đang chờ lên trước, sắp hết hạn lên trước. */
export const sortProposals = (views: ProposalView[], now: number) =>
  [...views].sort(
    (a, b) =>
      Number(isOpen(b.proposal, now)) - Number(isOpen(a.proposal, now)) ||
      a.proposal.expires_at.localeCompare(b.proposal.expires_at),
  )

export function joinProposals(proposals: Proposal[], vehicles: Vehicle[]): ProposalView[] {
  const vehicleById = new Map(vehicles.map((v) => [v.id, v]))
  return proposals.map((proposal) => ({
    proposal,
    to: proposal.to_station,
    vehicle: 'vehicle_id' in proposal ? vehicleById.get(proposal.vehicle_id) : undefined,
    from: 'from_station' in proposal ? proposal.from_station : undefined,
  }))
}

/** Duyệt là thực thi ngay, nên nút phải nói rõ việc sẽ làm. */
export function describeProposal({ proposal, vehicle, from, to }: ProposalView) {
  const plate = vehicle?.plate ?? 'không rõ biển số'
  const toName = stationName(to)
  switch (proposal.type) {
    case 'reserve': {
      const unit = `${to.kind === 'swap' ? 'ngăn' : 'trụ'} ${proposal.unit_label}`
      return {
        title: `Đưa xe ${plate} đến ${toName}${to.kind === 'swap' ? ' đổi pin' : ''}, giữ ${unit}`,
        approve: `Duyệt và giữ ${unit}`,
        done: `Đã giữ ${unit} tại ${toName}`,
      }
    }
    case 'redirect':
      return {
        title: `Chuyển xe ${plate} từ ${from ? stationName(from) : 'trạm cũ'} sang ${toName}`,
        approve: 'Duyệt và đổi trạm',
        done: `Đã đổi trạm sang ${toName}`,
      }
    case 'battery_transfer':
      return {
        title: `Chuyển ${proposal.battery_count} pin đã sạc từ ${from ? stationName(from) : 'trạm khác'} đến ${toName}`,
        approve: `Duyệt và chuyển ${proposal.battery_count} pin`,
        done: `Đã tạo lệnh chuyển ${proposal.battery_count} pin`,
      }
  }
}
