import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { ActionFunctionArgs } from 'react-router'

const NOW = new Date('2026-12-24T03:00:00Z')

// Dữ liệu mẫu nằm trong bộ nhớ của module, nên nạp lại module cho mỗi test.
async function setup() {
  const { decisionAction } = await import('./decisionAction')
  const { listProposals } = await import('../api/proposals')
  const send = (proposalId: string, body: Record<string, string>) =>
    decisionAction({
      params: { proposalId },
      request: new Request('http://localhost/', { method: 'POST', body: new URLSearchParams(body) }),
    } as unknown as ActionFunctionArgs)
  const find = async (id: string) => (await listProposals()).find((p) => p.id === id)
  return { send, find }
}

beforeEach(() => {
  vi.resetModules()
  vi.useFakeTimers({ now: NOW, toFake: ['Date'] })
})
afterEach(() => vi.useRealTimers())

describe('duyệt và từ chối đề xuất', () => {
  it('duyệt rồi thì không duyệt lại được', async () => {
    const { send, find } = await setup()
    expect(await send('P1', { decision: 'approve' })).toEqual({ ok: true, decision: 'approve' })
    expect((await find('P1'))?.status).toBe('approved')
    expect(await send('P1', { decision: 'approve' })).toEqual({
      ok: false,
      message: 'Đề xuất này đã được xử lý trước đó',
    })
  })
  it('không duyệt được đề xuất đã hết hạn', async () => {
    const { send, find } = await setup()
    vi.setSystemTime(NOW.getTime() + 3_600_000)
    expect(await send('P1', { decision: 'approve' })).toEqual({
      ok: false,
      message: 'Đề xuất đã hết hạn, không xử lý được nữa',
    })
    expect((await find('P1'))?.status).toBe('pending')
  })
  it('từ chối bắt buộc có lý do', async () => {
    const { send, find } = await setup()
    expect(await send('P1', { decision: 'reject', note: '  ' })).toEqual({ ok: false, message: 'Nhập lý do từ chối' })
    expect((await find('P1'))?.status).toBe('pending')
    expect(await send('P1', { decision: 'reject', note: 'Trạm bảo trì' })).toEqual({ ok: true, decision: 'reject' })
    expect(await find('P1')).toMatchObject({ status: 'rejected', decision_note: 'Trạm bảo trì' })
  })
})
