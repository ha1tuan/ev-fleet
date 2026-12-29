import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { Modal } from './Modal'

const render = (props: Partial<Parameters<typeof Modal>[0]> = {}) =>
  renderToStaticMarkup(
    <Modal open title="Thêm kịch bản" onClose={() => {}} {...props}>
      <p>Nội dung</p>
    </Modal>,
  )

describe('Modal', () => {
  it('mặc định rộng cỡ xl, vì form hai cột cần chỗ', () => {
    expect(render()).toContain('w-[min(64rem,calc(100vw-2rem))]')
  })

  it('hộp thoại hỏi lại một câu thì đặt cỡ nhỏ hơn', () => {
    const html = render({ size: 'sm' })
    expect(html).toContain('w-[min(28rem,calc(100vw-2rem))]')
    expect(html).not.toContain('w-[min(64rem,calc(100vw-2rem))]')
  })

  it('đóng thì không vẽ gì', () => {
    expect(render({ open: false })).toBe('')
  })
})
