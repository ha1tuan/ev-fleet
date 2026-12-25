import type { StationRef } from '@/features/stations'
import type { Vehicle } from '@/features/vehicles'

// Kiểu tạm cho dữ liệu mẫu: contracts/openapi.yaml chưa có schema. Đổi theo hợp đồng khi có.
type Base = {
  id: string
  /** Đề xuất mang sẵn trạm, vì web không tải hết danh sách trạm. */
  to_station: StationRef
  reason: string
  source: 'ai' | 'template'
  expires_at: string
  status: 'pending' | 'approved' | 'rejected'
  decision_note?: string
}
export type Proposal =
  | (Base & { type: 'reserve'; vehicle_id: string; unit_label: string })
  | (Base & { type: 'redirect'; vehicle_id: string; from_station: StationRef })
  | (Base & { type: 'battery_transfer'; from_station: StationRef; battery_count: number })

/** Đề xuất đã ghép với xe liên quan. */
export type ProposalView = { proposal: Proposal; vehicle?: Vehicle; from?: StationRef; to: StationRef }
