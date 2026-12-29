import { listDemandCells } from '@/features/demand'
import { listVehicles } from '@/features/vehicles'

/** Bản đồ chỉ cần xe và nhu cầu; trạm lấy theo ô vector ngay trong bản đồ. */
export async function loader() {
  const [vehicles, demandCells] = await Promise.all([listVehicles(), listDemandCells()])
  return { vehicles, demandCells }
}
