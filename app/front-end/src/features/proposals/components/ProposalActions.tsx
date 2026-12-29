import clsx from 'clsx'
import { useEffect, useEffectEvent, useState, type ReactNode } from 'react'
import { useFetcher } from 'react-router'
import { Button } from '@/shared/ui/Button'
import { Icon, type IconName } from '@/shared/ui/Icon'
import { useToast } from '@/shared/ui/Toast'
import type { DecisionResult } from '../model/decisionAction'
import { describeProposal } from '../model/proposalRules'
import type { ProposalView } from '../model/types'
import { RejectForm } from './RejectForm'

type Props = { view: ProposalView; open: boolean; children?: ReactNode }

function Outcome({ icon, tone = 'text-body', children }: { icon: IconName; tone?: string; children: ReactNode }) {
  return (
    <p className={clsx('mt-2.5 flex items-center gap-2 font-semibold', tone)}>
      <Icon name={icon} />
      {children}
    </p>
  )
}

/** Nút duyệt, từ chối, hoặc kết quả nếu đã xử lý. `children` là nút phụ đặt cuối hàng. */
export function ProposalActions({ view, open, children }: Props) {
  const { proposal } = view
  const fetcher = useFetcher<DecisionResult>()
  const toast = useToast()
  const [rejecting, setRejecting] = useState(false)
  const text = describeProposal(view)
  const action = `/proposals/${proposal.id}/decision`

  const announce = useEffectEvent((result: DecisionResult) => {
    if (!result.ok) toast(result.message, 'error')
    else toast(result.decision === 'approve' ? text.done : 'Đã từ chối đề xuất')
  })
  useEffect(() => {
    if (fetcher.data) announce(fetcher.data)
  }, [fetcher.data])

  if (proposal.status === 'approved')
    return (
      <Outcome icon="check" tone="text-success">
        {text.done}
      </Outcome>
    )
  if (proposal.status === 'rejected') return <Outcome icon="close">Đã từ chối: {proposal.decision_note}</Outcome>
  if (!open) return <Outcome icon="clock">Đề xuất đã hết hạn, không duyệt được nữa</Outcome>
  if (rejecting) return <RejectForm fetcher={fetcher} action={action} onCancel={() => setRejecting(false)} />

  const busy = fetcher.state !== 'idle'
  return (
    <div className="mt-3.5 flex flex-wrap gap-2">
      <Button
        tone="primary"
        disabled={busy}
        onClick={() => fetcher.submit({ decision: 'approve' }, { method: 'post', action })}
      >
        {text.approve}
      </Button>
      <Button disabled={busy} onClick={() => setRejecting(true)}>
        Từ chối
      </Button>
      {children}
    </div>
  )
}
