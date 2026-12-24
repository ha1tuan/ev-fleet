import type { ComponentProps } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { findParentKey } from './findParentKey'
import { initials } from './initials'
import { Sidebar } from './Sidebar'
import type { SidebarItem } from './types'

const items: SidebarItem[] = [
  { key: 'a', label: 'Mục A', icon: 'home', to: '/a', badge: 3 },
  { type: 'divider' },
  {
    type: 'group',
    label: 'Nhóm',
    children: [
      { key: 'menu', label: 'Mục cha', icon: 'station', children: [{ key: 'child', label: 'Mục con', to: '/child' }] },
      { key: 'off', label: 'Mục khóa', icon: 'pin', to: '/off', disabled: true },
    ],
  },
]
const account = { name: 'Trần Minh Anh', detail: 'Người vận hành' }
const render = (props: Partial<ComponentProps<typeof Sidebar>> & { selectedKey: string }) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <Sidebar brand={{ key: 'home', to: '/home', title: 'Thử', logoFull: '/full.svg', logoCompact: '/compact.png' }} items={items} {...props} />
    </MemoryRouter>,
  )

describe('Sidebar', () => {
  it('tìm mục cha của mục con nằm trong nhóm', () => {
    expect(findParentKey(items, 'child')).toBe('menu')
    expect(findParentKey(items, 'a')).toBeUndefined()
  })
  it('đánh dấu mục đang chọn và hiện số đếm', () => {
    const html = render({ selectedKey: 'a' })
    expect(html.match(/aria-current="page"/g)).toHaveLength(1)
    expect(html).toMatch(/href="\/a"[^>]*>.*Mục A.*>3</)
  })
  it('tự mở mục cha khi mục con được chọn', () => {
    expect(render({ selectedKey: 'child' })).toContain('aria-expanded="true"')
    expect(render({ selectedKey: 'a' })).toContain('aria-expanded="false"')
  })
  it('mục bị khóa không phải là link', () => {
    const html = render({ selectedKey: 'a' })
    expect(html).not.toContain('href="/off"')
    expect(html).toContain('aria-disabled="true"')
  })
  it('khi thu gọn, mục cha vẫn có tên cho trình đọc màn hình', () => {
    expect(render({ selectedKey: 'a', collapsed: true })).toContain('aria-label="Mục cha"')
  })
  it('nút thu gọn nằm cạnh tên, trước menu, và chỉ có khi truyền onCollapse', () => {
    const html = render({ selectedKey: 'a', onCollapse: () => {} })
    expect(html.indexOf('aria-label="Thu gọn thanh bên"')).toBeGreaterThan(0)
    expect(html.indexOf('aria-label="Thu gọn thanh bên"')).toBeLessThan(html.indexOf('<nav'))
    expect(render({ selectedKey: 'a', collapsed: true, onCollapse: () => {} })).toContain(
      'aria-label="Mở rộng thanh bên"',
    )
    expect(render({ selectedKey: 'a' })).not.toContain('Thu gọn')
  })
  it('logo là link về trang chủ khi mở đầy đủ, là nút mở rộng khi thu gọn', () => {
    expect(render({ selectedKey: 'a', onCollapse: () => {} })).toMatch(/href="\/home"[^>]*><img src="\/full.svg" alt="Thử"/)
    const html = render({ selectedKey: 'a', collapsed: true, onCollapse: () => {} })
    expect(html).not.toContain('href="/home"')
    expect(html.slice(0, html.indexOf('<nav')).match(/<button/g)).toHaveLength(1)
    expect(render({ selectedKey: 'a', collapsed: true })).toContain('src="/compact.png" alt="Thử"')
  })
  it('hiện tài khoản ở chân thanh bên, thu gọn vẫn đọc được tên', () => {
    const html = render({ selectedKey: 'a', account })
    expect(html.indexOf('Trần Minh Anh')).toBeGreaterThan(html.indexOf('</nav>'))
    expect(render({ selectedKey: 'a', account, collapsed: true })).toContain('role="img" aria-label="Trần Minh Anh"')
  })
  it('lấy chữ cái đầu của họ và tên', () => {
    expect(initials('Trần Minh Anh')).toBe('TA')
    expect(initials(' đức ')).toBe('Đ')
  })
})
