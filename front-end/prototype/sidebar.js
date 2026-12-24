// Sidebar dùng chung. Nội dung hoàn toàn do mảng `items` quyết định, cách dùng giống Menu của Ant Design.
//
// Item là một trong ba dạng:
//   { key, label, icon?, badge?, badgeTone?: 'brand' | 'danger', disabled?, children?: Item[] }
//   { type: 'group', label, children: Item[] }
//   { type: 'divider' }
//
// Props: brand { icon, title, subtitle }, items, selectedKey, openKeys, collapsed, onSelect(key), onCollapse(collapsed)
import { icon } from './icons.js'

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c])
const contains = (item, key) => item.key === key || (item.children ?? []).some((c) => contains(c, key))

export function createSidebar(root, initial) {
  let props = { items: [], openKeys: [], collapsed: false, ...initial }

  const badge = (item) =>
    item.badge ? `<span class="sb-badge sb-badge--${item.badgeTone ?? 'brand'}">${esc(item.badge)}</span>` : ''

  const leaf = (item, inSub) => {
    const inner = `${inSub ? '' : icon(item.icon ?? 'pin', 'sb-icon')}<span class="sb-label">${esc(item.label)}</span>${badge(item)}`
    return item.disabled
      ? `<li class="sb-li"><span class="sb-item" aria-disabled="true">${inner}</span></li>`
      : `<li class="sb-li"><a class="sb-item" href="#/${encodeURIComponent(item.key)}" data-key="${esc(item.key)}"${item.key === props.selectedKey ? ' aria-current="page"' : ''}>${inner}</a></li>`
  }

  const parent = (item) => {
    const open = !props.collapsed && props.openKeys.includes(item.key)
    const active = contains(item, props.selectedKey)
    return `<li class="sb-li">
      <button type="button" class="sb-item${active ? ' sb-item--parent-active' : ''}" data-open="${esc(item.key)}" aria-expanded="${open}">
        ${icon(item.icon ?? 'pin', 'sb-icon')}<span class="sb-label">${esc(item.label)}</span>${badge(item)}${icon('chevronDown', 'sb-chevron')}
      </button>
      <div class="sb-sub"${open || props.collapsed ? '' : ' hidden'}>
        <p class="sb-sub-title">${esc(item.label)}</p>
        <ul>${item.children.map((c) => leaf(c, true)).join('')}</ul>
      </div>
    </li>`
  }

  const node = (item) => {
    if (item.type === 'divider') return '<li class="sb-divider" role="separator"></li>'
    if (item.type === 'group')
      return `<li class="sb-group"><p class="sb-group-label">${esc(item.label)}</p><ul>${item.children.map(node).join('')}</ul></li>`
    return item.children?.length ? parent(item) : leaf(item, false)
  }

  function render() {
    const focused = root.contains(document.activeElement) ? document.activeElement.dataset : {}
    const scroll = root.querySelector('.sb-nav')?.scrollTop ?? 0
    root.className = `sb${props.collapsed ? ' sb--collapsed' : ''}`
    root.innerHTML = `
      <div class="sb-brand">
        <span class="sb-mark">${icon(props.brand.icon, 'sb-mark-icon')}</span>
        <span class="sb-brand-text"><strong>${esc(props.brand.title)}</strong><span>${esc(props.brand.subtitle)}</span></span>
      </div>
      <nav class="sb-nav" aria-label="Điều hướng chính"><ul>${props.items.map(node).join('')}</ul></nav>
      <div class="sb-foot">
        <button type="button" class="sb-item" data-toggle="1" aria-label="${props.collapsed ? 'Mở rộng' : 'Thu gọn'} thanh bên">
          ${icon('collapse', 'sb-icon')}<span class="sb-label">${props.collapsed ? 'Mở rộng' : 'Thu gọn'}</span>
        </button>
      </div>`
    root.querySelector('.sb-nav').scrollTop = scroll
    // Vẽ lại không được làm mất vị trí focus của bàn phím.
    const [attr, value] = Object.entries(focused)[0] ?? []
    if (attr) root.querySelector(`[data-${attr}="${CSS.escape(value)}"]`)?.focus()
  }

  root.addEventListener('click', (e) => {
    const el = e.target.closest('[data-key],[data-open],[data-toggle]')
    if (!el) return
    if (el.dataset.key) {
      e.preventDefault()
      props.onSelect?.(el.dataset.key)
    } else if (el.dataset.toggle) {
      setProps({ collapsed: !props.collapsed })
      props.onCollapse?.(props.collapsed)
    } else if (!props.collapsed) {
      const k = el.dataset.open
      setProps({ openKeys: props.openKeys.includes(k) ? props.openKeys.filter((x) => x !== k) : [...props.openKeys, k] })
    }
  })

  // Mũi tên lên/xuống chuyển giữa các mục đang hiện.
  root.addEventListener('keydown', (e) => {
    if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return
    const list = [...root.querySelectorAll('a.sb-item, button.sb-item')].filter((x) => x.checkVisibility({ visibilityProperty: true }))
    const i = list.indexOf(document.activeElement)
    if (i < 0) return
    e.preventDefault()
    list[(i + (e.key === 'ArrowDown' ? 1 : -1) + list.length) % list.length].focus()
  })

  function setProps(next) {
    const moved = next.selectedKey && next.selectedKey !== props.selectedKey
    props = { ...props, ...next }
    if (moved) {
      // Mục con được chọn thì mở mục cha.
      const flat = props.items.flatMap((i) => (i.type === 'group' ? i.children : [i]))
      const p = flat.find((i) => i.children && contains(i, props.selectedKey))
      if (p && !props.openKeys.includes(p.key)) props.openKeys = [...props.openKeys, p.key]
    }
    render()
  }
  render()
  return { setProps, getProps: () => props }
}
