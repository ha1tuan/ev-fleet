import type { Vehicle } from '@/features/vehicles'

const BINS = 20
const BIN_PCT = 100 / BINS
const GAP = 2
const BIN_PADDING = 6
const MAX_CELL_HEIGHT = 12
const HEADROOM = 30
const FLOOR = 8
export const PACK_CAP = 14

const binOf = (pct: number) => Math.min(BINS - 1, Math.floor(pct / BIN_PCT))

/**
 * Xếp mỗi xe thành một ô trong "viên pin": trục ngang là mức pin, mỗi cột rộng 5%.
 * `all` quyết định chiều cao, để lọc theo loại xe không làm khung nhảy.
 */
export function layoutPack(shown: Vehicle[], all: Vehicle[], width: number) {
  const inner = Math.max(0, width - PACK_CAP)
  const binWidth = inner / BINS
  const perRow = binWidth >= 40 ? 4 : binWidth >= 26 ? 3 : 2
  const cellWidth = Math.max(1, (binWidth - BIN_PADDING) / perRow - GAP)
  const cellHeight = Math.min(cellWidth, MAX_CELL_HEIGHT)
  const counts = Array<number>(BINS).fill(0)
  for (const vehicle of all) counts[binOf(vehicle.battery_pct)]++
  const height = Math.ceil(Math.max(1, ...counts) / perRow) * (cellHeight + GAP) + HEADROOM

  const filled = Array<number>(BINS).fill(0)
  const cells = [...shown]
    .sort((a, b) => a.battery_pct - b.battery_pct)
    .map((vehicle) => {
      const bin = binOf(vehicle.battery_pct)
      const index = filled[bin]++
      return {
        vehicle,
        x: 2 + bin * binWidth + BIN_PADDING / 2 + (index % perRow) * (cellWidth + GAP),
        y: height - FLOOR - (Math.floor(index / perRow) + 1) * (cellHeight + GAP),
      }
    })
  return { cells, cellWidth, cellHeight, height, inner, at: (pct: number) => 2 + (inner * pct) / 100 }
}
