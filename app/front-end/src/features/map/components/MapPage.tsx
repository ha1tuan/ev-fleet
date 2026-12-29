import { useMemo, useState } from 'react'
import { useLoaderData, useSearchParams } from 'react-router'
import type { LayerVisibility } from '../model/fleetLayers'
import type { loader } from '../model/loader'
import { pinBandOf } from '../model/mapFilters'
import { readMapQuery } from '../model/mapQuery'
import { FleetMap } from './FleetMap'
import { LayerToggle } from './LayerToggle'
import { MapFilters } from './MapFilters'
import { MapLegend } from './MapLegend'

export function MapPage() {
  const { vehicles, demandCells } = useLoaderData<typeof loader>()
  const [params] = useSearchParams()
  const [layers, setLayers] = useState<LayerVisibility>({ stations: true, vehicles: true, demand: false })
  const query = useMemo(() => readMapQuery(params), [params])

  const shown = useMemo(
    () => (query.pin ? vehicles.filter((v) => pinBandOf(v.battery_pct) === query.pin) : vehicles),
    [vehicles, query.pin],
  )

  return (
    <div className="relative h-full min-h-120 overflow-hidden">
      <h1 className="sr-only">Bản đồ trạm và xe</h1>
      <FleetMap vehicles={shown} demandCells={demandCells} layers={layers} slots={query.slots} />
      <MapFilters query={query} layers={layers} />
      <LayerToggle layers={layers} onChange={setLayers} />
      <MapLegend layers={layers} />
    </div>
  )
}
