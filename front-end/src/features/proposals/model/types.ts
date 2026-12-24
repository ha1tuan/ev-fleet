import type { Station } from '@/features/stations'
import type { Vehicle } from '@/features/vehicles'

// Kiểu tạm cho dữ liệu mẫu: contracts/openapi.yaml chưa có schema. Đổi theo hợp đồng khi có.
type Base = {
  id: string
  to_station_id: string
  reason: string
  source: 'ai' | 'template'
  expires_at: string
  status: 'pending' | 'approved' | 'rejected'
  decision_note?: string
}
export type Proposal =
  | (Base & { type: 'reserve'; vehicle_id: string; unit_label: string })
  | (Base & { type: 'redirect'; vehicle_id: string; from_station_id: string })
  | (Base & { type: 'battery_transfer'; from_station_id: string; battery_count: number })

/** Đề xuất đã ghép với xe và trạm liên quan. */
export type ProposalView = { proposal: Proposal; vehicle?: Vehicle; from?: Station; to: Station }
