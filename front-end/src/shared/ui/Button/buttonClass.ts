import clsx from 'clsx'

const tones = {
  primary: 'border-action bg-action text-white hover:border-action-hover hover:bg-action-hover',
  secondary: 'border-line-strong bg-white text-ink-soft hover:bg-hover',
  danger: 'border-danger bg-danger text-white hover:border-danger-hover hover:bg-danger-hover',
  ghost: 'border-transparent text-action hover:bg-hover',
}
export type ButtonTone = keyof typeof tones

/** Dùng cho link trông như nút; còn lại dùng <Button>. */
export const buttonClass = (tone: ButtonTone = 'secondary', className?: string) =>
  clsx(
    'inline-flex min-h-9 items-center justify-center gap-2 rounded-lg border px-3 py-1.5 font-semibold transition-colors',
    'disabled:cursor-not-allowed disabled:border-line disabled:bg-line disabled:text-muted',
    tones[tone],
    className,
  )
