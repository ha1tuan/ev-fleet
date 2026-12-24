import clsx from 'clsx'
import bike from '../assets/bike.png'
import car from '../assets/car.png'
import type { VehicleType } from '../model/types'

const source = { car, bike }
const sizes = { sm: 'h-6.5 w-auto', md: 'h-10 w-14', lg: 'h-18 w-28' }

type Props = { type: VehicleType; size?: keyof typeof sizes }

/** Ảnh minh họa; loại xe luôn đi kèm biển số hoặc nhãn chữ nên để alt trống. */
export function VehicleImage({ type, size = 'md' }: Props) {
  return <img src={source[type]} alt="" className={clsx('shrink-0 object-contain', sizes[size])} />
}
