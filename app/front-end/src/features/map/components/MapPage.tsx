import { useMemo, useState } from 'react'
import { useLoaderData, useSearchParams } from 'react-router'
import { isOpen, joinProposals, useExpiryClock } from '@/features/proposals'
import { getStation, nextSlot, pinText, pinTone } from '@/features/stations'
import { batteryBand } from '@/features/vehicles'
import { useResult } from '@/shared/lib/useResult'
import type { LayerVisibility } from '../model/fleetLayers'
import type { loader } from '../model/loader'
import { matches, readMapQuery } from '../model/mapQuery'
import { pickSelection } from '../model/selection'
import { BrowsePanel } from './BrowsePanel'
import { FleetMap } from './FleetMap'
import { LayerToggle } from './LayerToggle'
import { MapLegend } from './MapLegend'
import { ProposalDetail } from './ProposalDetail'
import { StationDetail } from './StationDetail'
import type { PinnedStation } from './StationPin'
import { VehicleDetail } from './VehicleDetail'

export function MapPage() {
  const data = useLoaderData<typeof loader>()
  const { vehicles, proposals, demandCells } = data
  const [params] = useSearchParams()
  const [layers, setLayers] = useState<LayerVisibility>({ stations: true, vehicles: true, demand: false })
  const now = useExpiryClock(proposals)
  const query = useMemo(() => readMapQuery(params), [params])
  const { tab, band, q } = query

  const views = useMemo(() => joinProposals(proposals, vehicles), [proposals, vehicles])
  const openViews = views.filter((v) => isOpen(v.proposal, now))
  const filtered = useMemo(
    () =>
      tab === 'vehicles'
        ? vehicles.filter((v) => (!band || batteryBand(v.battery_pct) === band) && matches(v.plate, q))
        : vehicles,
    [vehicles, tab, band, q],
  )

  const { proposal, detailId, vehicle } = pickSelection(query, proposals, vehicles)
  const view = proposal && views.find((v) => v.proposal.id === proposal.id)
  const detail = useResult(
    detailId ?? '',
    data.stationDetail,
    (signal) => getStation(detailId ?? '', signal),
    nextSlot,
  )
  const station = detail.data
  const pins: PinnedStation[] = []
  if (view?.from) pins.push({ station: view.from, tone: 'normal' })
  if (station) pins.push({ station, tone: pinTone(station), text: pinText(station) })
  else if (view) pins.push({ station: view.to, tone: 'normal' })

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
        pins={pins}
        demandCells={demandCells}
        layers={layers}
        query={query}
        station={view ? undefined : station}
        vehicle={vehicle}
        view={view}
      />
      <section
        aria-label="Danh sách và chi tiết"
        className="absolute inset-x-2 bottom-2 flex h-[48%] flex-col overflow-hidden rounded-2xl bg-white shadow-float md:inset-x-auto md:top-4 md:bottom-4 md:left-4 md:h-auto md:w-90"
      >
        {view ? (
          <ProposalDetail view={view} detail={detail} open={isOpen(view.proposal, now)} query={query} />
        ) : detailId ? (
          <StationDetail detail={detail} vehicles={vehicles} views={openViews} query={query} />
        ) : vehicle ? (
          <VehicleDetail vehicle={vehicle} nearbyStations={data.nearbyStations} views={openViews} query={query} />
        ) : (
          <BrowsePanel
            query={query}
            stationList={data.stationList}
            stationTotal={data.stationTotal}
            stationCategories={data.stationCategories}
            vehicleCount={vehicles.length}
            vehicles={filtered}
          />
        )}
      </section>
      <LayerToggle layers={layers} onChange={setLayers} />
      <MapLegend layers={layers} />
    </div>
  )
}
