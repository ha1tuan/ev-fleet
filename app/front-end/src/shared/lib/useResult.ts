import { useCallback, useEffect, useEffectEvent, useReducer, useRef, useState } from 'react'
import type { ApiError } from '../api/errors'
import { toResult, type Result } from '../api/result'

export type ResultState<T> = {
  key: string
  /** Lượt tải mới nhất. Phản hồi của lượt cũ bị bỏ qua. */
  run: number
  data?: T
  /** Lúc nhận `data`, tính bằng mili giây. */
  loadedAt?: number
  error?: ApiError
  loading: boolean
}
type ResultEvent<T> =
  | { type: 'start'; key: string; run: number }
  | { type: 'done'; run: number; result: Result<T>; at: number }

export const emptyState = <T>(key: string): ResultState<T> => ({ key, run: 0, loading: true })

export function reduceResult<T>(state: ResultState<T>, event: ResultEvent<T>): ResultState<T> {
  if (event.type === 'start') {
    const { key, run } = event
    return key === state.key ? { ...state, run, loading: true } : { key, run, loading: true }
  }
  if (event.run !== state.run) return state
  const { key, run } = state
  return event.result.ok
    ? { key, run, data: event.result.data, loadedAt: event.at, loading: false }
    : { ...state, error: event.result.error, loading: false }
}

export type Loadable<T> = Pick<ResultState<T>, 'data' | 'loadedAt' | 'error' | 'loading'> & { retry: () => void }

/**
 * Hiện dữ liệu loader đã xin (`initial`), rồi tự tải lại bằng `load` vào lúc `reloadAt` cho biết.
 * `initial` trống nghĩa là chưa cần tải gì.
 * `key` là mục đang xem: đổi mục thì xóa dữ liệu cũ, tải lại cùng mục mà lỗi thì giữ dữ liệu cũ.
 */
export function useResult<T>(
  key: string,
  initial: Promise<Result<T>> | undefined,
  load: (signal: AbortSignal) => Promise<T>,
  reloadAt?: (now: number) => number,
): Loadable<T> {
  const [state, dispatch] = useReducer(reduceResult<T>, key, emptyState<T>)
  const [attempt, setAttempt] = useState(0)
  const lastRun = useRef(0)
  const active = initial !== undefined
  const retry = useCallback(() => setAttempt((n) => n + 1), [])

  const track = useEffectEvent((result: Promise<Result<T>>) => {
    const run = ++lastRun.current
    dispatch({ type: 'start', key, run })
    void result.then((value) => dispatch({ type: 'done', run, result: value, at: Date.now() }))
  })
  const reload = useEffectEvent((signal: AbortSignal) => track(toResult(load(signal))))

  useEffect(() => {
    if (initial) track(initial)
  }, [key, initial])

  useEffect(() => {
    if (attempt === 0) return
    const controller = new AbortController()
    reload(controller.signal)
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    if (!active || !reloadAt) return
    let timer: ReturnType<typeof setTimeout>
    const schedule = () => {
      timer = setTimeout(() => {
        retry()
        schedule()
      }, reloadAt(Date.now()) - Date.now())
    }
    schedule()
    return () => clearTimeout(timer)
  }, [active, reloadAt, retry])

  // Vừa đổi mục mà effect chưa chạy: không được hiện dữ liệu của mục trước.
  const { data, loadedAt, error, loading } = state.key === key ? state : emptyState<T>(key)
  return { data, loadedAt, error, loading, retry }
}
