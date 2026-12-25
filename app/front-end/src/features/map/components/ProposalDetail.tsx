import { Countdown, describeProposal, ProposalActions, TemplateNote, type ProposalView } from '@/features/proposals'
import { kindLabel, SimulatedNote, StationRow, type StationDetail } from '@/features/stations'
import { BatteryLevel, VehicleImage } from '@/features/vehicles'
import type { Loadable } from '@/shared/lib/useResult'
import { LoadError } from '@/shared/ui/LoadError'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { DetailPanel, DetailSection } from './DetailPanel'

/** `detail` là trạm đến; chưa tải được thì vẫn hiện tên trạm từ đề xuất. */
type Props = { view: ProposalView; detail: Loadable<StationDetail>; open: boolean; query: MapQuery }

export function ProposalDetail({ view, detail, open, query }: Props) {
  const { proposal, vehicle, to } = view
  const { data: station, error, loading, retry } = detail
  return (
    <DetailPanel query={query}>
      {vehicle && (
        <div className="mb-3 flex items-center gap-4">
          <VehicleImage type={vehicle.type} size="lg" />
          <BatteryLevel pct={vehicle.battery_pct} />
        </div>
      )}
      <h2 className="mb-1.5 text-lg font-bold">{describeProposal(view).title}</h2>
      {open && <Countdown until={proposal.expires_at} />}
      <p className="mt-1.5">{proposal.reason}</p>
      <TemplateNote proposal={proposal} />
      <ProposalActions key={proposal.id} view={view} open={open} />
      <DetailSection title="Trạm đến">
        {/* Lỗi chỉ ảnh hưởng số chỗ của trạm đến, phần còn lại của đề xuất vẫn dùng được. */}
        {error && (
          <LoadError error={error} retry={retry} loading={loading} staleAt={station?.simulated_at} className="mb-3" />
        )}
        <div className="-mx-3">
          <StationRow station={station ?? to} to={mapLink(query, { station: to.id })} note={kindLabel[to.kind]} />
        </div>
        {!station && loading && <p role="status">Đang tải số chỗ của trạm</p>}
        {station?.status === 'operational' && <SimulatedNote at={station.simulated_at} />}
      </DetailSection>
      <p className="mt-1.5 text-xs/4.5 text-muted">Đường nét đứt là đường thẳng, chưa phải lộ trình thật.</p>
    </DetailPanel>
  )
}
