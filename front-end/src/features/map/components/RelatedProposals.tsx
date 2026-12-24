import { Link } from 'react-router'
import { describeProposal, type ProposalView } from '@/features/proposals'
import { Icon } from '@/shared/ui/Icon'
import { mapLink, type MapQuery } from '../model/mapQuery'
import { DetailSection } from './DetailPanel'

export function RelatedProposals({ views, query }: { views: ProposalView[]; query: MapQuery }) {
  if (views.length === 0) return null
  return (
    <DetailSection title="Đề xuất chờ duyệt">
      <ul className="grid gap-1.5">
        {views.map((view) => (
          <li key={view.proposal.id}>
            <Link
              to={mapLink(query, { proposal: view.proposal.id })}
              className="flex gap-2 rounded-lg bg-tint-soft px-3 py-2.5 font-semibold text-action hover:bg-tint"
            >
              <Icon name="sparkle" />
              {describeProposal(view).title}
            </Link>
          </li>
        ))}
      </ul>
    </DetailSection>
  )
}
