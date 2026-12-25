const SLOT_MS = 600_000
// Chờ thêm một chút để máy chủ chắc chắn đã sang mốc mới.
const MARGIN_MS = 2_000

/** Lúc nên tải lại: ngay sau khi số mô phỏng đổi, cứ 10 phút một lần. */
export const nextSlot = (now: number) =>
  (Math.floor((now - MARGIN_MS) / SLOT_MS) + 1) * SLOT_MS + MARGIN_MS

/** Mốc 10 phút của số tải về lúc `loadedAt`. */
export const slotStart = (loadedAt: number) => new Date(Math.floor(loadedAt / SLOT_MS) * SLOT_MS).toISOString()
