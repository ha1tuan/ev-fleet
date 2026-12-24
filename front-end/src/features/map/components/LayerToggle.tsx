import clsx from 'clsx'
import { Icon, type IconName } from '@/shared/ui/Icon'
import type { LayerName, LayerVisibility } from '../model/fleetLayers'

const options: { name: LayerName; label: string; icon: IconName }[] = [
  { name: 'stations', label: 'Trạm', icon: 'station' },
  { name: 'vehicles', label: 'Xe', icon: 'car' },
  { name: 'demand', label: 'Nhu cầu', icon: 'chart' },
]

type Props = { layers: LayerVisibility; onChange: (layers: LayerVisibility) => void }

export function LayerToggle({ layers, onChange }: Props) {
  return (
    <div
      role="group"
      aria-label="Lớp hiển thị"
      className="absolute top-2 right-2 flex divide-x divide-line overflow-hidden rounded-lg bg-white shadow-float md:top-4 md:right-4"
    >
      {options.map(({ name, label, icon }) => (
        <button
          key={name}
          type="button"
          aria-pressed={layers[name]}
          onClick={() => onChange({ ...layers, [name]: !layers[name] })}
          className={clsx(
            'inline-flex h-10 items-center gap-2 px-2.5 font-semibold focus-visible:-outline-offset-2 md:px-3.5',
            layers[name] ? 'bg-tint text-action' : 'text-muted hover:bg-hover',
          )}
        >
          <Icon name={icon} />
          {label}
        </button>
      ))}
    </div>
  )
}
