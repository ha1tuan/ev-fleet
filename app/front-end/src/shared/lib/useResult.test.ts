import { describe, expect, it } from 'vitest'
import { ApiError } from '../api/errors'
import { emptyState, reduceResult, type ResultState } from './useResult'

const ok = (data: string) => ({ ok: true, data }) as const
const fail = { ok: false, error: new ApiError(0, 'NETWORK') } as const
const loaded: ResultState<string> = { key: 'A', run: 1, data: 'a', loadedAt: 100, loading: false }

describe('trạng thái tải dữ liệu', () => {
  it('bỏ qua phản hồi về muộn của mục trước', () => {
    let state = reduceResult(emptyState<string>('A'), { type: 'start', key: 'A', run: 1 })
    state = reduceResult(state, { type: 'start', key: 'B', run: 2 })
    state = reduceResult(state, { type: 'done', run: 1, result: ok('a'), at: 5 })
    expect(state).toEqual({ key: 'B', run: 2, loading: true })
    expect(reduceResult(state, { type: 'done', run: 2, result: ok('b'), at: 9 })).toEqual({
      key: 'B', run: 2, data: 'b', loadedAt: 9, loading: false,
    })
  })
  it('đổi mục thì xóa dữ liệu cũ, tải lại cùng mục thì giữ', () => {
    expect(reduceResult(loaded, { type: 'start', key: 'B', run: 2 }).data).toBeUndefined()
    expect(reduceResult(loaded, { type: 'start', key: 'A', run: 2 })).toEqual({ ...loaded, run: 2, loading: true })
  })
  it('tải lại lỗi thì giữ số cũ và giờ của số đó, tải được thì bỏ lỗi', () => {
    const again = reduceResult(loaded, { type: 'start', key: 'A', run: 2 })
    const broken = reduceResult(again, { type: 'done', run: 2, result: fail, at: 700 })
    expect(broken).toEqual({ ...loaded, run: 2, error: fail.error })
    const retry = reduceResult(broken, { type: 'start', key: 'A', run: 3 })
    const fixed = reduceResult(retry, { type: 'done', run: 3, result: ok('a2'), at: 800 })
    expect(fixed).toEqual({ key: 'A', run: 3, data: 'a2', loadedAt: 800, loading: false })
  })
})
