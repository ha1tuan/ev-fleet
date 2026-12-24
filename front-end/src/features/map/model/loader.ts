import { listDemandCells } from '@/features/demand'
import { listProposals } from '@/features/proposals'
import { listStations } from '@/features/stations'
import { listVehicles } from '@/features/vehicles'

export async function loader() {
  const [vehicles, stations, proposals, demandCells] = await Promise.all([
    listVehicles(),
    listStations(),
    listProposals(),
    listDemandCells(),
  ])
  return { vehicles, stations, proposals, demandCells }
}
