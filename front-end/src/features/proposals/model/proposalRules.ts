import type { Station } from '@/features/stations'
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

/** Bỏ qua đề xuất trỏ tới trạm không có trong danh sách. */
export function joinProposals(proposals: Proposal[], vehicles: Vehicle[], stations: Station[]): ProposalView[] {
  const vehicleById = new Map(vehicles.map((v) => [v.id, v]))
  const stationById = new Map(stations.map((s) => [s.id, s]))
  return proposals.flatMap((proposal) => {
    const to = stationById.get(proposal.to_station_id)
    if (!to) return []
    return {
      proposal,
      to,
      vehicle: 'vehicle_id' in proposal ? vehicleById.get(proposal.vehicle_id) : undefined,
      from: 'from_station_id' in proposal ? stationById.get(proposal.from_station_id) : undefined,
    }
  })
}

/** Duyệt là thực thi ngay, nên nút phải nói rõ việc sẽ làm. */
export function describeProposal({ proposal, vehicle, from, to }: ProposalView) {
  const plate = vehicle?.plate ?? 'không rõ biển số'
  switch (proposal.type) {
    case 'reserve': {
      const unit = `${to.kind === 'swap' ? 'ngăn' : 'trụ'} ${proposal.unit_label}`
      return {
        title: `Đưa xe ${plate} đến ${to.name}${to.kind === 'swap' ? ' đổi pin' : ''}, giữ ${unit}`,
        approve: `Duyệt và giữ ${unit}`,
        done: `Đã giữ ${unit} tại ${to.name}`,
      }
    }
    case 'redirect':
      return {
        title: `Chuyển xe ${plate} từ ${from?.name ?? 'trạm cũ'} sang ${to.name}`,
        approve: 'Duyệt và đổi trạm',
        done: `Đã đổi trạm sang ${to.name}`,
      }
    case 'battery_transfer':
      return {
        title: `Chuyển ${proposal.battery_count} pin đã sạc từ ${from?.name ?? 'trạm khác'} đến ${to.name}`,
        approve: `Duyệt và chuyển ${proposal.battery_count} pin`,
        done: `Đã tạo lệnh chuyển ${proposal.battery_count} pin`,
      }
  }
}
