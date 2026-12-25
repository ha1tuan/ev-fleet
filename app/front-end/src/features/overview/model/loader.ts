import type { LoaderFunctionArgs } from 'react-router'
import { getDemandForecast } from '@/features/demand'
import { listProposals } from '@/features/proposals'
import { listStations } from '@/features/stations'
import { listVehicles } from '@/features/vehicles'
import { toResult } from '@/shared/api/result'

/** Trạm còn ít chỗ nhất, trạm không hoạt động xếp sau cùng. */
export const listBusyStations = (signal?: AbortSignal) => listStations({ sort_by: 'free', page_size: 6 }, signal)

export async function loader({ request }: LoaderFunctionArgs) {
  // Không await: API lỗi thì chỉ khối trạm báo lỗi.
  const busyStations = toResult(listBusyStations(request.signal))
  const [vehicles, proposals, forecast] = await Promise.all([
    listVehicles(),
    listProposals(),
    getDemandForecast(),
  ])
  return { vehicles, busyStations, proposals, forecast, loadedAt: new Date().toISOString() }
}
