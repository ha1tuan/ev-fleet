import type { Proposal } from '../model/types'

export function TemplateNote({ proposal }: { proposal: Proposal }) {
  if (proposal.source !== 'template') return null
  return <p className="mt-1.5 text-xs/4.5 text-muted">Lý do soạn theo mẫu</p>
}
