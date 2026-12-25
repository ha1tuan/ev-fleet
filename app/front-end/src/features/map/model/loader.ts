import type { LoaderFunctionArgs } from 'react-router'
import { listDemandCells } from '@/features/demand'
import { listProposals } from '@/features/proposals'
import { ALL_CATEGORIES, getStation, listStations, type StationDetail, type StationPage } from '@/features/stations'
import { listVehicles } from '@/features/vehicles'
import { toResult, type Result } from '@/shared/api/result'
import { readMapQuery } from './mapQuery'
import { nearbyQuery, pickSelection } from './selection'
import { listStationPages } from './stationPages'

/** Chỉ có phần mà khung bên trái đang cần. */
type StationData = {
  stationList?: Promise<Result<StationPage>>
  /** Chỉ dùng `total`: tổng số trạm khi không lọc. */
  stationTotal?: Promise<Result<StationPage>>
  stationDetail?: Promise<Result<StationDetail>>
  nearbyStations?: Promise<Result<StationPage>>
}

export const countStations = (signal?: AbortSignal) => listStations({ page_size: 1 }, signal)

/** Phần của trạm là promise không bao giờ reject: trang hiện ngay, API lỗi thì chỉ khung liên quan báo lỗi. */
export async function loader({ request }: LoaderFunctionArgs) {
  const [vehicles, proposals, demandCells] = await Promise.all([listVehicles(), listProposals(), listDemandCells()])
  const { signal } = request
  const query = readMapQuery(new URL(request.url).searchParams)
  const { detailId, vehicle } = pickSelection(query, proposals, vehicles)

  const stations: StationData = {}
  if (detailId) stations.stationDetail = toResult(getStation(detailId, signal))
  else if (vehicle) stations.nearbyStations = toResult(listStations(nearbyQuery(vehicle), signal))
  else {
    if (query.tab === 'stations') stations.stationList = toResult(listStationPages(query, signal))
    const filtered = query.q || query.categories.length !== ALL_CATEGORIES.length
    const unfiltered = filtered ? undefined : stations.stationList
    stations.stationTotal = unfiltered ?? toResult(countStations(signal))
  }
  return { vehicles, proposals, demandCells, ...stations }
}
