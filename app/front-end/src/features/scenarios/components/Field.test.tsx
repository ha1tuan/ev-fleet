import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { Field } from './Field'

describe('Field', () => {
  it('nhãn, ô nhập và chú thích xếp từ trên xuống, không giãn ra cho đầy dòng', () => {
    const html = renderToStaticMarkup(
      <Field label="Mã" hint="Chữ thường, số và gạch dưới.">
        <input />
      </Field>,
    )
    // content-start giữ ô nhập của hai cột ngang nhau khi một cột có chú thích dài hơn.
    expect(html).toContain('content-start')
    expect(html).toContain('Mã')
    expect(html).toContain('Chữ thường, số và gạch dưới.')
  })

  it('không có chú thích thì không vẽ dòng chú thích', () => {
    const html = renderToStaticMarkup(
      <Field label="Tên kịch bản">
        <input />
      </Field>,
    )
    expect(html).toContain('Tên kịch bản')
    expect(html).not.toContain('text-sm text-muted')
  })
})
