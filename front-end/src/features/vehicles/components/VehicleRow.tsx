import { Link } from 'react-router'
import type { Vehicle } from '../model/types'
import { BatteryLevel } from './BatteryLevel'
import { VehicleImage } from './VehicleImage'

type Props = { vehicle: Vehicle; to: string; note: string }

export function VehicleRow({ vehicle, to, note }: Props) {
  return (
    <Link to={to} className="grid grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-3 rounded-lg px-3 py-2 hover:bg-hover">
      <VehicleImage type={vehicle.type} />
      <span>
        <b className="block font-semibold text-ink">{vehicle.plate}</b>
        <span className="text-xs">{note}</span>
      </span>
      <BatteryLevel pct={vehicle.battery_pct} />
    </Link>
  )
}
