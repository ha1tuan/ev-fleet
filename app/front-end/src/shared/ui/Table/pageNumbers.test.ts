import { describe, expect, it } from 'vitest'
import { GAP, lastPageOf, pageNumbers, rowOffsetOf } from './pageNumbers'

describe('pageNumbers', () => {
  it('ít trang thì hiện hết, không có dấu ba chấm', () => {
    expect(pageNumbers(1, 5)).toEqual([1, 2, 3, 4, 5])
  })

  it('đang ở giữa thì cắt hai đầu', () => {
    expect(pageNumbers(10, 20)).toEqual([1, GAP, 9, 10, 11, GAP, 20])
  })

  it('đang ở đầu thì chỉ cắt phía sau', () => {
    expect(pageNumbers(2, 20)).toEqual([1, 2, 3, GAP, 20])
  })

  it('đang ở cuối thì chỉ cắt phía trước', () => {
    expect(pageNumbers(19, 20)).toEqual([1, GAP, 18, 19, 20])
  })

  it('khoảng trống đúng một trang thì hiện số đó, không hiện ba chấm', () => {
    expect(pageNumbers(3, 5, 1)).toEqual([1, 2, 3, 4, 5])
  })

  it('trang ngoài khoảng thì kẹp về trong khoảng', () => {
    expect(pageNumbers(99, 3)).toEqual([1, 2, 3])
    expect(pageNumbers(0, 3)).toEqual([1, 2, 3])
  })

  it('không có trang nào thì trả mảng rỗng', () => {
    expect(pageNumbers(1, 0)).toEqual([])
  })
})

describe('lastPageOf', () => {
  it('chia hết và chia dư', () => {
    expect(lastPageOf(40, 20)).toBe(2)
    expect(lastPageOf(41, 20)).toBe(3)
  })

  it('không có dòng nào vẫn là trang 1', () => {
    expect(lastPageOf(0, 20)).toBe(1)
  })
})

describe('rowOffsetOf', () => {
  it('trang đầu bắt đầu từ 0, trang sau cộng dồn', () => {
    expect(rowOffsetOf(1, 20)).toBe(0)
    expect(rowOffsetOf(3, 20)).toBe(40)
  })
})
