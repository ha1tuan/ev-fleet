import type { ActionFunctionArgs } from 'react-router'
import { approveProposal, ProposalError, rejectProposal } from '../api/proposals'

export type DecisionResult = { ok: true; decision: 'approve' | 'reject' } | { ok: false; message: string }

const messages: Record<ProposalError['code'], string> = {
  PROPOSAL_STALE: 'Đề xuất đã hết hạn, không xử lý được nữa',
  PROPOSAL_NOT_PENDING: 'Đề xuất này đã được xử lý trước đó',
}

/** Sau action, router tự tải lại dữ liệu trang nên danh sách và số đếm luôn khớp. */
export async function decisionAction({ request, params }: ActionFunctionArgs): Promise<DecisionResult> {
  const form = await request.formData()
  const id = params.proposalId ?? ''
  try {
    if (form.get('decision') === 'approve') {
      await approveProposal(id)
      return { ok: true, decision: 'approve' }
    }
    const note = String(form.get('note') ?? '').trim()
    if (!note) return { ok: false, message: 'Nhập lý do từ chối' }
    await rejectProposal(id, note)
    return { ok: true, decision: 'reject' }
  } catch (error) {
    if (error instanceof ProposalError) return { ok: false, message: messages[error.code] }
    throw error
  }
}
