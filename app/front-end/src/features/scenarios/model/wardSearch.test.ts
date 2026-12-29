import { describe, expect, it } from 'vitest'
import { wardMatches } from './wardSearch'

describe('wardMatches', () => {
  it('gõ không dấu vẫn ra phường có dấu', () => {
    expect(wardMatches('Phường Ba Đình', 'ba dinh')).toBe(true)
    expect(wardMatches('Phường Bồ Đề', 'bo de')).toBe(true)
  })

  it('không phân biệt chữ hoa chữ thường', () => {
    expect(wardMatches('Phường Ba Đình', 'BA ĐÌNH')).toBe(true)
  })

  it('khớp cả khi gõ giữa tên', () => {
    expect(wardMatches('Xã An Khánh', 'khanh')).toBe(true)
  })

  it('không khớp thì trả false', () => {
    expect(wardMatches('Phường Ba Đình', 'cau giay')).toBe(false)
  })

  it('chưa gõ gì thì hiện hết', () => {
    expect(wardMatches('Phường Ba Đình', '   ')).toBe(true)
  })
})
