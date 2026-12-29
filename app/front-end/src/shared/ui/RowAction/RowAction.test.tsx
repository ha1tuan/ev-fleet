import { renderToStaticMarkup } from 'react-dom/server'
import { expect, test } from 'vitest'
import { RowAction } from './RowAction'

const html = (danger = false) =>
  renderToStaticMarkup(<RowAction icon="edit" label="Sửa" onClick={() => {}} danger={danger} />)

test('chỉ có icon nên tên việc phải nằm ở aria-label', () => {
  expect(html()).toContain('aria-label="Sửa"')
})

test('không in chữ ra nút, tránh vừa icon vừa chữ', () => {
  expect(html()).not.toMatch(/>[^<]*Sửa[^<]*</)
})

test('việc mất dữ liệu thì nút đỏ', () => {
  expect(html(true)).toContain('text-danger')
  expect(html(false)).not.toContain('text-danger')
})
