import clsx from 'clsx'
import { Link } from 'react-router'
import { BatteryLevel, VehicleImage } from '@/features/vehicles'
import { buttonClass } from '@/shared/ui/Button'
import { Icon } from '@/shared/ui/Icon'
import { describeProposal } from '../model/proposalRules'
import type { ProposalView } from '../model/types'
import { Countdown } from './Countdown'
import { ProposalActions } from './ProposalActions'
import { TemplateNote } from './TemplateNote'

type Props = { view: ProposalView; open: boolean }

export function ProposalCard({ view, open }: Props) {
  const { proposal, vehicle } = view
  return (
    <article className="grid gap-x-4 gap-y-2 py-5 md:grid-cols-[3.5rem_minmax(0,1fr)]">
      {vehicle ? (
        <VehicleImage type={vehicle.type} />
      ) : (
        <Icon name="battery" className="size-10 text-action md:mx-auto" />
      )}
      <div>
        <div className="flex flex-col justify-between gap-x-4 md:flex-row">
          <h3 className={clsx('text-base', open ? 'font-semibold' : 'font-medium text-muted')}>
            {describeProposal(view).title}
          </h3>
          {open && <Countdown until={proposal.expires_at} />}
        </div>
        <p className="mt-1.5">
          {vehicle && (
            <span className="mr-2.5">
              <BatteryLevel pct={vehicle.battery_pct} />
            </span>
          )}
          {proposal.reason}
        </p>
        <TemplateNote proposal={proposal} />
        <ProposalActions view={view} open={open}>
          <Link to={`/map?proposal=${proposal.id}`} className={buttonClass('ghost')}>
            <Icon name="pin" />
            Xem trên bản đồ
          </Link>
        </ProposalActions>
      </div>
    </article>
  )
}
