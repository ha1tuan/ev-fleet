import { mockProposals } from '@/mocks/data'
import { isOpen } from '../model/proposalRules'
import type { Proposal } from '../model/types'

// DỮ LIỆU MẪU: backend chưa có endpoint này. Quyết định chỉ lưu trong bộ nhớ, tải lại trang là mất.
let proposals = mockProposals

export class ProposalError extends Error {
  readonly code: 'PROPOSAL_STALE' | 'PROPOSAL_NOT_PENDING'
  constructor(code: ProposalError['code']) {
    super(code)
    this.code = code
  }
}

export const listProposals = async (): Promise<Proposal[]> => proposals

async function decide(id: string, patch: Pick<Proposal, 'status' | 'decision_note'>) {
  const found = proposals.find((p) => p.id === id)
  if (found?.status !== 'pending') throw new ProposalError('PROPOSAL_NOT_PENDING')
  if (!isOpen(found, Date.now())) throw new ProposalError('PROPOSAL_STALE')
  proposals = proposals.map((p) => (p.id === id ? { ...p, ...patch } : p))
}

export const approveProposal = (id: string) => decide(id, { status: 'approved' })
export const rejectProposal = (id: string, note: string) => decide(id, { status: 'rejected', decision_note: note })
