import { describe, expect, it } from 'vitest'
import { mapLink, readMapQuery } from './mapQuery'

describe('bộ lọc bản đồ trên URL', () => {
  it('không có gì trên URL thì không lọc', () => {
    expect(readMapQuery(new URLSearchParams(''))).toEqual({})
  })

  it('đọc mức pin và chỗ trống, bỏ qua giá trị lạ', () => {
    expect(readMapQuery(new URLSearchParams('pin=mid&slots=full'))).toEqual({ pin: 'mid', slots: 'full' })
    expect(readMapQuery(new URLSearchParams('pin=x&slots=y'))).toEqual({})
  })

  it('link giữ bộ lọc còn lại, bỏ lọc thì sạch URL', () => {
    const query = readMapQuery(new URLSearchParams('pin=low&slots=free'))
    expect(mapLink(query, { slots: 'full' })).toBe('/map?pin=low&slots=full')
    expect(mapLink(query, { pin: undefined })).toBe('/map?slots=free')
    expect(mapLink({}, {})).toBe('/map')
  })
})
