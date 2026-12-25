import { getAccount } from '@/features/account'
import { listProposals } from '@/features/proposals'

export const layoutLoader = async () => {
  const [account, proposals] = await Promise.all([getAccount(), listProposals()])
  return { account, proposals }
}

export type LayoutData = Awaited<ReturnType<typeof layoutLoader>>
