import type { ReactNode } from 'react'

type Props = {
  label: string
  /** Câu giải thích dưới ô nhập. Bỏ trống thì không có dòng này. */
  hint?: string
  children: ReactNode
}

/**
 * Một ô nhập có nhãn. `content-start` là phần quan trọng: trong lưới hai cột, cột nào có
 * chú thích dài hơn sẽ kéo cao cả dòng, không có nó thì ô nhập hai cột lệch nhau.
 */
export function Field({ label, hint, children }: Props) {
  return (
    <label className="grid content-start gap-1">
      <span className="font-semibold text-ink-soft">{label}</span>
      {children}
      {hint && <span className="text-sm text-muted">{hint}</span>}
    </label>
  )
}
