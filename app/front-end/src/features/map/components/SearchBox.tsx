import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Icon } from '@/shared/ui/Icon'

const MAX_LENGTH = 100

type Props = {
  label: string
  value: string
  onSearch: (text: string) => void
  /** Chờ người dùng ngừng gõ chừng này mili giây rồi mới tìm. 0 là tìm ngay. */
  delayMs?: number
}

export function SearchBox({ label, value, onSearch, delayMs = 0 }: Props) {
  const [text, setText] = useState(value)
  const sent = useRef(value)

  const search = useEffectEvent((next: string) => {
    if (next === sent.current) return
    sent.current = next
    onSearch(next)
  })
  useEffect(() => {
    const timer = setTimeout(() => search(text), delayMs)
    return () => clearTimeout(timer)
  }, [text, delayMs])

  // URL đổi từ nơi khác, ví dụ nút quay lại của trình duyệt.
  useEffect(() => {
    if (value === sent.current) return
    sent.current = value
    setText(value)
  }, [value])

  return (
    <label className="flex h-11 items-center gap-2 rounded-lg border border-line-strong px-3 focus-within:border-action focus-within:ring-1 focus-within:ring-action">
      <Icon name="search" />
      <input
        type="search"
        value={text}
        maxLength={MAX_LENGTH}
        onChange={(event) => setText(event.target.value)}
        placeholder={label}
        aria-label={label}
        className="min-w-0 flex-1 text-ink outline-none placeholder:text-muted"
      />
    </label>
  )
}
