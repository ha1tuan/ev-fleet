import { getDemandForecast } from '@/features/demand'
import { listProposals } from '@/features/proposals'
import { listStations } from '@/features/stations'
import { listVehicles } from '@/features/vehicles'

export async function loader() {
  const [vehicles, stations, proposals, forecast] = await Promise.all([
    listVehicles(),
    listStations(),
    listProposals(),
    getDemandForecast(),
  ])
  return { vehicles, stations, proposals, forecast, loadedAt: new Date().toISOString() }
}
