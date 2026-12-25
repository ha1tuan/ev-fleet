import { expect, it } from 'vitest'
import { nextSlot, slotStart } from './slot'

const at = (time: string) => Date.parse(`2026-12-24T${time}Z`)

it('mốc kế tiếp là mốc 10 phút cộng 2 giây', () => {
  expect(nextSlot(at('08:03:00'))).toBe(at('08:10:02'))
  expect(nextSlot(at('08:10:00'))).toBe(at('08:10:02'))
  expect(nextSlot(at('08:10:02'))).toBe(at('08:20:02'))
})

it('mốc của số đang hiện', () => {
  expect(slotStart(at('08:19:59'))).toBe('2026-12-24T08:10:00.000Z')
})
