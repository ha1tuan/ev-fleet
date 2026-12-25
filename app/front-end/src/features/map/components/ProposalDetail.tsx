import { Countdown, describeProposal, ProposalActions, TemplateNote, type ProposalView } from '@/features/proposals'
import { kindLabel, SimulatedNote, StationRow, type StationDetail } from '@/features/stations'
import { BatteryLevel, VehicleImage } from '@/features/vehicles'
import type { Loadable } from '@/shared/lib/useResult'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { DetailPanel, DetailSection } from './DetailPanel'

/** `detail` là trạm đến; chưa tải được thì vẫn hiện tên trạm từ đề xuất. */
type Props = { view: ProposalView; detail: Loadable<StationDetail>; open: boolean; query: MapQuery }

export function ProposalDetail({ view, detail, open, query }: Props) {
  const { proposal, vehicle, to } = view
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
        <div className="-mx-3">
          <StationRow station={detail.data ?? to} to={mapLink(query, { station: to.id })} note={kindLabel[to.kind]} />
        </div>
        {detail.data?.status === 'operational' && <SimulatedNote at={detail.data.simulated_at} />}
      </DetailSection>
      <p className="mt-1.5 text-xs/4.5 text-muted">Đường nét đứt là đường thẳng, chưa phải lộ trình thật.</p>
    </DetailPanel>
  )
}
