import clsx from 'clsx'
import { batteryBands } from '@/features/vehicles'
import type { LayerVisibility } from '../model/fleetLayers'
import { BandDot } from './BandDot'

const heat = ['bg-heat-1', 'bg-heat-2', 'bg-heat-3', 'bg-heat-4', 'bg-heat-5']
const stationNote = 'Số trên trạm là số chỗ còn trống. Số mô phỏng.'

export function MapLegend({ layers }: { layers: LayerVisibility }) {
  if (!layers.stations && !layers.vehicles && !layers.demand) return null
  return (
    <>
      {/* Khung chú giải bị ẩn trên màn hình hẹp, nhưng số mô phỏng thì luôn phải ghi rõ. */}
      {layers.stations && (
        <p
          className="absolute top-12 right-2 max-w-48 rounded-lg bg-white px-2.5 py-1.5 text-xs/4.5 font-semibold text-ink-soft shadow-float md:hidden"
        >
          {stationNote}
        </p>
      )}
      <div className="absolute right-4 bottom-9 hidden gap-2.5 rounded-lg bg-white px-3.5 py-3 text-xs/4.5 shadow-float md:grid">
        {layers.vehicles && (
          <div>
            <p className="font-semibold text-ink-soft">Màu pin trên bản đồ</p>
            <ul>
              {batteryBands.map((band) => (
                <li key={band.key} className="flex items-center gap-2">
                  <BandDot band={band.key} />
                  {band.label}
                </li>
              ))}
            </ul>
          </div>
        )}
        {layers.stations && (
          <div className="max-w-48">
            <p className="font-semibold text-ink-soft">{stationNote}</p>
            <p>Vòng tròn là cụm, số bên trong là số trạm.</p>
          </div>
        )}
        {layers.demand && (
          <div>
            <p className="font-semibold text-ink-soft">Nhu cầu sạc 1 giờ tới</p>
            <div className="mt-1 flex items-center">
              <span className="pr-1.5">Thấp</span>
              {heat.map((color) => (
                <i key={color} className={clsx('h-3 w-6', color)} />
              ))}
              <span className="pl-1.5">Cao</span>
            </div>
          </div>
        )}
      </div>
    </>
  )
}
