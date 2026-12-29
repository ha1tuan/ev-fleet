import { describe, expect, it } from 'vitest'
import type { MapQuery } from './mapQuery'
import { routeIssueOf, routeRequestOf } from './routeRequest'

const query = (change: Partial<MapQuery> = {}): MapQuery => ({ vehicle: 'car', ...change })

describe('khi nào mới gọi API tìm đường', () => {
  it('đủ hai điểm khác nhau thì có request, kèm loại xe', () => {
    // Quyết định 2 ở mục 8 của thiết kế: mở link có sẵn hai điểm là tìm luôn.
    expect(routeRequestOf(query({ start: '21.0285,105.8542', end: '21.0045,105.8430' }))).toEqual({
      start: '21.0285,105.8542',
      end: '21.0045,105.8430',
      vehicle: 'car',
    })
  })

  it('loại xe đi theo query, không cố định car', () => {
    const request = routeRequestOf(query({ start: '21.0285,105.8542', end: '21.0045,105.8430', vehicle: 'motorbike' }))
    expect(request?.vehicle).toBe('motorbike')
  })

  it('thiếu một trong hai điểm thì không gọi', () => {
    expect(routeRequestOf(query({ start: '21.0285,105.8542' }))).toBeUndefined()
    expect(routeRequestOf(query({ end: '21.0045,105.8430' }))).toBeUndefined()
    expect(routeRequestOf(query())).toBeUndefined()
  })

  it('điểm đi trùng điểm đến thì không gọi, kể cả khi viết khác nhau', () => {
    // Review Focus 1: backend trả 400 INVALID_REQUEST, không việc gì phải hỏi.
    expect(routeRequestOf(query({ start: '21.0285,105.8542', end: '21.0285,105.8542' }))).toBeUndefined()
    expect(routeRequestOf(query({ start: '21.0285,105.8542', end: ' 21.02850 , 105.85420 ' }))).toBeUndefined()
  })

  it('tọa độ sai dạng thì không gọi', () => {
    expect(routeRequestOf(query({ start: 'Hồ Gươm', end: '21.0045,105.8430' }))).toBeUndefined()
    expect(routeRequestOf(query({ start: '21.0285,105.8542', end: '999,105.8430' }))).toBeUndefined()
  })

  it('bộ lọc không liên quan không đổi request', () => {
    const points = { start: '21.0285,105.8542', end: '21.0045,105.8430' } as const
    expect(routeRequestOf(query({ ...points, pin: 'low' }))).toEqual(routeRequestOf(query({ ...points, slots: 'free' })))
  })
})

describe('lý do không gọi được API', () => {
  it('hai điểm trùng nhau thì nêu lý do', () => {
    expect(routeIssueOf({ vehicle: 'car', start: '21.0285,105.8542', end: ' 21.02850 , 105.85420 ' })).toBe(
      'same-point',
    )
  })

  it('chưa đủ hai điểm thì chưa phải lý do gì', () => {
    expect(routeIssueOf({ vehicle: 'car', start: '21.0285,105.8542' })).toBeUndefined()
  })

  it('hai điểm khác nhau thì không có lý do', () => {
    expect(routeIssueOf({ vehicle: 'car', start: '21.0285,105.8542', end: '21.0045,105.8430' })).toBeUndefined()
  })
})
