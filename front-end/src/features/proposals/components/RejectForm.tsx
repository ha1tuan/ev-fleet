import { useId } from 'react'
import type { FetcherWithComponents } from 'react-router'
import { Button } from '@/shared/ui/Button'
import type { DecisionResult } from '../model/decisionAction'

type Props = {
  fetcher: FetcherWithComponents<DecisionResult>
  action: string
  onCancel: () => void
}

export function RejectForm({ fetcher, action, onCancel }: Props) {
  const id = useId()
  const busy = fetcher.state !== 'idle'
  return (
    <fetcher.Form method="post" action={action} className="mt-3.5">
      <label htmlFor={id} className="mb-1.5 block font-semibold text-ink-soft">
        Lý do từ chối
      </label>
      <textarea
        id={id}
        name="note"
        rows={2}
        required
        maxLength={200}
        autoFocus
        className="block w-full rounded-lg border border-line-strong px-3 py-2 text-ink"
      />
      <div className="mt-2 flex flex-wrap gap-2">
        <Button type="submit" tone="danger" name="decision" value="reject" disabled={busy}>
          Từ chối đề xuất
        </Button>
        <Button tone="ghost" onClick={onCancel} disabled={busy}>
          Quay lại
        </Button>
      </div>
    </fetcher.Form>
  )
}
