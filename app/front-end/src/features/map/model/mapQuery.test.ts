import { describe, expect, it } from 'vitest'
import { mapLink, readMapQuery } from './mapQuery'

describe('bộ lọc bản đồ trên URL', () => {
  // `vehicle` luôn có mặt vì `car` là mặc định, đặt ở một chỗ duy nhất là `readMapQuery`.
  it('không có gì trên URL thì không lọc', () => {
    expect(readMapQuery(new URLSearchParams(''))).toEqual({ vehicle: 'car' })
  })

  it('đọc mức pin và chỗ trống, bỏ qua giá trị lạ', () => {
    expect(readMapQuery(new URLSearchParams('pin=mid&slots=full'))).toEqual({
      pin: 'mid',
      slots: 'full',
      vehicle: 'car',
    })
    expect(readMapQuery(new URLSearchParams('pin=x&slots=y'))).toEqual({ vehicle: 'car' })
  })

  it('link giữ bộ lọc còn lại, bỏ lọc thì sạch URL', () => {
    const query = readMapQuery(new URLSearchParams('pin=low&slots=free'))
    expect(mapLink(query, { slots: 'full' })).toBe('/map?pin=low&slots=full')
    expect(mapLink(query, { pin: undefined })).toBe('/map?slots=free')
    expect(mapLink({ vehicle: 'car' }, {})).toBe('/map')
  })
})

describe('tuyến đường trên URL', () => {
  it('đọc điểm đi, điểm đến và loại xe', () => {
    const query = readMapQuery(
      new URLSearchParams('start=21.0285,105.8542&end=21.0045,105.843&vehicle=motorbike'),
    )
    expect(query.start).toBe('21.0285,105.8542')
    expect(query.end).toBe('21.0045,105.843')
    expect(query.vehicle).toBe('motorbike')
  })

  it('giữ điểm đi, điểm đến khi đổi bộ lọc', () => {
    // mapLink dựng lại URL từ đầu, nên thiếu ba khóa này là tuyến đường biến mất.
    const query = readMapQuery(new URLSearchParams('start=21.0285,105.8542&end=21.0045,105.843&pin=low'))
    const link = mapLink(query, { pin: undefined })
    expect(link).toContain('start=21.0285%2C105.8542')
    expect(link).toContain('end=21.0045%2C105.843')
    expect(link).not.toContain('pin=')
  })

  it('bỏ qua tọa độ sai dạng trên URL', () => {
    const query = readMapQuery(new URLSearchParams('start=abc&end=21,0045 105,843'))
    expect(query.start).toBeUndefined()
    expect(query.end).toBeUndefined()
  })

  it('loại xe lạ hoặc thiếu thì về car', () => {
    expect(readMapQuery(new URLSearchParams('vehicle=bike')).vehicle).toBe('car')
    expect(readMapQuery(new URLSearchParams('')).vehicle).toBe('car')
  })

  it('car là mặc định nên không cần nằm trên URL', () => {
    const query = readMapQuery(new URLSearchParams('start=21.0285,105.8542&end=21.0045,105.843'))
    expect(mapLink(query, {})).not.toContain('vehicle=')
    expect(mapLink(query, { vehicle: 'motorbike' })).toContain('vehicle=motorbike')
  })
})
