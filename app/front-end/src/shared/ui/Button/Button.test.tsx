import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { Button } from './Button'

const render = (props: Partial<Parameters<typeof Button>[0]> = {}) =>
  renderToStaticMarkup(<Button {...props}>Lưu</Button>)

describe('Button', () => {
  it('nút chính là nút đặc của antd', () => {
    expect(render({ tone: 'primary' })).toContain('ant-btn-primary')
  })

  it('nút xóa mang màu cảnh báo của antd, không tự tô bằng class', () => {
    expect(render({ tone: 'danger' })).toContain('ant-btn-dangerous')
  })

  it('nút phụ trong bảng là nút chữ, không có viền', () => {
    expect(render({ tone: 'ghost' })).toContain('ant-btn-link')
  })

  it('mặc định là nút viền, và không submit nhầm form', () => {
    const html = render()
    expect(html).toContain('ant-btn-default')
    expect(html).toContain('type="button"')
  })
})
