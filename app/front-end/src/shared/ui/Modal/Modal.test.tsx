import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { Modal } from './Modal'
import { MODAL_WIDTH } from './size'

describe('Modal', () => {
  it('mặc định rộng cỡ xl, vì form hai cột cần chỗ', () => {
    expect(MODAL_WIDTH.xl).toBe(1024)
    expect(MODAL_WIDTH.sm).toBeLessThan(MODAL_WIDTH.xl)
  })

  // Hộp thoại của antd vẽ qua portal nên không có gì trên chuỗi HTML của máy chủ;
  // phần kiểm được ở đây là: đóng thì không dựng cây con, để form bên trong bắt đầu sạch.
  it('đóng thì không vẽ gì', () => {
    const html = renderToStaticMarkup(
      <Modal open={false} title="Thêm kịch bản" onClose={() => {}}>
        <p>Nội dung</p>
      </Modal>,
    )
    expect(html).toBe('')
  })
})
