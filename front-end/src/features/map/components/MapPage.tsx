import { useMemo, useState } from 'react'
import { useLoaderData, useSearchParams } from 'react-router'
import { isOpen, joinProposals, useExpiryClock } from '@/features/proposals'
import { batteryBand } from '@/features/vehicles'
import type { LayerVisibility } from '../model/fleetLayers'
import type { loader } from '../model/loader'
import { matches, readMapQuery } from '../model/mapQuery'
import { BrowsePanel } from './BrowsePanel'
import { FleetMap } from './FleetMap'
import { LayerToggle } from './LayerToggle'
import { MapLegend } from './MapLegend'
import { ProposalDetail } from './ProposalDetail'
import { StationDetail } from './StationDetail'
import { VehicleDetail } from './VehicleDetail'

export function MapPage() {
  const { vehicles, stations, proposals, demandCells } = useLoaderData<typeof loader>()
  const [params] = useSearchParams()
  const [layers, setLayers] = useState<LayerVisibility>({ stations: true, vehicles: true, demand: false })
  const now = useExpiryClock(proposals)
  const query = readMapQuery(params)
  const { tab, band, q } = query

  const views = useMemo(() => joinProposals(proposals, vehicles, stations), [proposals, vehicles, stations])
  const openViews = views.filter((v) => isOpen(v.proposal, now))
  const filtered = useMemo(
    () =>
      tab === 'vehicles'
        ? vehicles.filter((v) => (!band || batteryBand(v.battery_pct) === band) && matches(v.plate, q))
        : vehicles,
    [vehicles, tab, band, q],
  )

  // Chỉ một mục được chọn: đề xuất, rồi đến trạm, rồi đến xe.
  const view = views.find((v) => v.proposal.id === query.proposal)
  const station = view ? undefined : stations.find((s) => s.id === query.station)
  const vehicle = view || station ? undefined : vehicles.find((v) => v.id === query.vehicle)

  // Xe đang chọn luôn phải có trên bản đồ, dù không khớp bộ lọc.
  const highlighted = view?.vehicle ?? vehicle
  const shown = useMemo(
    () => (highlighted && !filtered.includes(highlighted) ? [...filtered, highlighted] : filtered),
    [filtered, highlighted],
  )

  return (
    <div className="relative h-full min-h-120 overflow-hidden">
      <h1 className="sr-only">Bản đồ trạm và xe</h1>
      <FleetMap
        vehicles={shown}
        stations={stations}
        demandCells={demandCells}
        layers={layers}
        query={query}
        station={station}
        vehicle={vehicle}
        view={view}
      />
      <section
        aria-label="Danh sách và chi tiết"
        className="absolute inset-x-2 bottom-2 flex h-[48%] flex-col overflow-hidden rounded-2xl bg-white shadow-float md:inset-x-auto md:top-4 md:bottom-4 md:left-4 md:h-auto md:w-90"
      >
        {view ? (
          <ProposalDetail view={view} open={isOpen(view.proposal, now)} query={query} />
        ) : station ? (
          <StationDetail station={station} vehicles={vehicles} views={openViews} query={query} />
        ) : vehicle ? (
          <VehicleDetail vehicle={vehicle} stations={stations} views={openViews} query={query} />
        ) : (
          <BrowsePanel query={query} stations={stations} vehicleCount={vehicles.length} vehicles={filtered} />
        )}
      </section>
      <LayerToggle layers={layers} onChange={setLayers} />
      <MapLegend layers={layers} />
    </div>
  )
}
