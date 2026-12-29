import { describe, expect, it } from 'vitest'
import { formatPoint, parsePoint } from './latLng'

describe('đọc tọa độ người dùng gõ', () => {
  it('đọc vĩ độ trước, kinh độ sau', () => {
    expect(parsePoint('21.0285,105.8542')).toEqual({ lat: 21.0285, lng: 105.8542 })
  })

  it('bỏ qua khoảng trắng thừa', () => {
    expect(parsePoint(' 21.0285 , 105.8542 ')).toEqual({ lat: 21.0285, lng: 105.8542 })
  })

  it('nhận số âm', () => {
    expect(parsePoint('-21.0285,-105.8542')).toEqual({ lat: -21.0285, lng: -105.8542 })
  })

  it('nhận điểm ngoài Hà Nội, vì chỉ GraphHopper mới phán về vùng bản đồ', () => {
    expect(parsePoint('10.77,106.70')).toEqual({ lat: 10.77, lng: 106.7 })
  })

  it.each([
    ['thiếu kinh độ', '21.0285'],
    ['thừa phần', '21.0285,105.8542,0'],
    ['dấu phẩy thập phân kiểu Việt Nam', '21,0285 105,8542'],
    ['lẫn chữ', '21abc,105.8542'],
    ['rỗng', ''],
    ['chỉ dấu phẩy', ','],
    ['thiếu vế sau', '21.0285,'],
    ['vĩ độ ngoài khoảng', '91,105.8542'],
    ['kinh độ ngoài khoảng', '21.0285,181'],
    ['không phải số', 'nan,105.8542'],
    ['vô cực', 'Infinity,105.8542'],
  ])('từ chối khi %s', (_name, text) => {
    expect(parsePoint(text)).toBeUndefined()
  })
})

describe('dựng chuỗi tọa độ', () => {
  it('làm tròn 6 chữ số khi điền từ điểm bấm trên bản đồ', () => {
    expect(formatPoint({ lat: 21.02850123, lng: 105.85420987 })).toBe('21.028501,105.85421')
  })

  it('đi vòng lại ra đúng điểm cũ', () => {
    const point = { lat: 21.0285, lng: 105.8542 }
    expect(parsePoint(formatPoint(point))).toEqual(point)
  })
})
