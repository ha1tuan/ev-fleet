import { isOpen, sortProposals } from '../model/proposalRules'
import type { ProposalView } from '../model/types'
import { ProposalCard } from './ProposalCard'

type Props = { views: ProposalView[]; now: number }

export function ProposalList({ views, now }: Props) {
  if (views.length === 0) return <p>Không có đề xuất nào. Đề xuất mới sẽ hiện ở đây khi có xe hoặc trạm cần xử lý.</p>
  return (
    <div className="divide-y divide-line">
      {sortProposals(views, now).map((view) => (
        <ProposalCard key={view.proposal.id} view={view} open={isOpen(view.proposal, now)} />
      ))}
    </div>
  )
}
