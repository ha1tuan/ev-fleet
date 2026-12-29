import { describe, expect, it } from 'vitest'
import { draftOf, fieldsOf, syncDraft } from './routeDraft'

const url = { start: '21.0285,105.8542', end: '', vehicle: 'car' } as const

describe('ô nhập của bảng tìm đường', () => {
  it('URL không đổi thì giữ nguyên chữ đang gõ', () => {
    const typed = { ...draftOf(url), typed: { ...url, end: '21.0045,105.84' } }
    expect(syncDraft(typed, url)).toBe(typed)
  })

  it('URL đổi ô nào thì chép lại ô đó, ô kia giữ chữ đang gõ', () => {
    // Gõ tay điểm đến rồi bấm bản đồ chọn điểm đi: chữ đã gõ không được mất.
    const typed = { ...draftOf(url), typed: { ...url, end: '21.0045,105.84' } }
    const next = syncDraft(typed, { ...url, start: '21.03,105.85' })
    expect(next.typed).toEqual({ start: '21.03,105.85', end: '21.0045,105.84', vehicle: 'car' })
  })

  it('URL đổi loại xe thì ô nhập theo, tọa độ đang gõ vẫn còn', () => {
    const typed = { ...draftOf(url), typed: { ...url, end: '21.0045,105.84' } }
    const next = syncDraft(typed, { ...url, vehicle: 'motorbike' })
    expect(next.typed).toEqual({ start: '21.0285,105.8542', end: '21.0045,105.84', vehicle: 'motorbike' })
  })

  it('đọc được ô trống từ URL thiếu tham số', () => {
    expect(fieldsOf({ vehicle: 'motorbike' })).toEqual({ start: '', end: '', vehicle: 'motorbike' })
  })
})
