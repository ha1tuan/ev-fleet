import type { Proposal } from '@/features/proposals'
import type { StationQuery } from '@/features/stations'
import type { Vehicle } from '@/features/vehicles'
import type { MapQuery } from './mapQuery'

/** Chỉ một mục được chọn: đề xuất, rồi đến trạm, rồi đến xe. Loader và trang phải hiểu giống nhau. */
export function pickSelection(query: MapQuery, proposals: Proposal[], vehicles: Vehicle[]) {
  const proposal = proposals.find((p) => p.id === query.proposal)
  if (proposal) return { proposal, detailId: proposal.to_station.id }
  if (query.station) return { detailId: query.station }
  const vehicle = vehicles.find((v) => v.id === query.vehicle)
  return vehicle ? { vehicle } : {}
}

const NEAR_LIMIT = 3

/** Trạm gần xe còn chỗ. Xe máy đổi pin ở tủ, ô tô sạc ở trụ. */
export const nearbyQuery = ({ type, lat, lng }: Vehicle): StationQuery => ({
  ...(type === 'bike' ? { kind: 'swap' } : { kind: 'charging', vehicle_type: 'car' }),
  has_free: true,
  sort_by: 'distance',
  near_lat: lat,
  near_lng: lng,
  page_size: NEAR_LIMIT,
})
