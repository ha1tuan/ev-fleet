import type { ButtonHTMLAttributes } from 'react'
import { buttonClass, type ButtonTone } from './buttonClass'

type Props = Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'style'> & { tone?: ButtonTone }

export function Button({ tone, className, type = 'button', ...rest }: Props) {
  return <button type={type} className={buttonClass(tone, className)} {...rest} />
}
