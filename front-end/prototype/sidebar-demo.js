import { createSidebar } from './sidebar.js'
import { icon, iconNames } from './icons.js'
import { navItems } from './nav-items.js'

const $ = (id) => document.getElementById(id)
const brand = { icon: 'car', title: 'EV Fleet', subtitle: 'Điều hành Hà Nội' }
let items = navItems(5)
let added = 0

const live = createSidebar($('live'), {
  brand, items, selectedKey: 'overview',
  onSelect: (selectedKey) => { live.setProps({ selectedKey }); code() },
  onCollapse: code,
})
for (const [id, props] of Object.entries({
  s1: { items: navItems(5), selectedKey: 'scorecards', openKeys: ['station'] },
  s2: { items: navItems(5), selectedKey: 'map', collapsed: true },
  s3: { items: [...navItems(12), { type: 'divider' }, ...Array.from({ length: 12 }, (_, i) => ({ key: `x${i}`, label: `Mục thêm ${i + 1}`, icon: iconNames[i], disabled: i === 3 }))], selectedKey: 'x1' },
})) {
  const s = createSidebar($(id), { brand, ...props, onSelect: (selectedKey) => s.setProps({ selectedKey }) })
}

// Nơi có thể thêm: gốc, từng nhóm, từng mục cha.
const targets = () => {
  const out = [['', 'Cấp ngoài cùng', items]]
  const walk = (list) => list.forEach((i) => {
    if (!i.children) return
    out.push([i.key ?? i.label, i.type === 'group' ? `Nhóm ${i.label}` : `Mục ${i.label}`, i.children])
    walk(i.children)
  })
  walk(items)
  return out
}
function options() {
  const keep = $('add').parent.value
  $('add').parent.replaceChildren(...targets().map(([v, t]) => new Option(t, v)))
  $('add').parent.value = keep
}
$('icons').innerHTML = iconNames.filter((n) => !/^(chevron|arrow|close|collapse|plus|minus|menu)/.test(n))
  .map((n) => `<label title="${n}"><input type="radio" name="icon" value="${n}" aria-label="${n}"${n === 'userCheck' ? ' checked' : ''} />${icon(n)}</label>`).join('')

function code() {
  const p = live.getProps()
  const js = JSON.stringify(items, null, 2).replace(/"([a-zA-Z]+)":/g, '$1:').replace(/"/g, "'")
  $('code').textContent = `<Sidebar
  brand={{ icon: 'car', title: 'EV Fleet' }}
  items={items}
  selectedKey="${p.selectedKey}"
  collapsed={${p.collapsed}}
  onSelect={(key) => navigate(key)}
  onCollapse={setCollapsed}
/>

const items: SidebarItem[] = ${js}`
}

$('add').addEventListener('submit', (e) => {
  e.preventDefault()
  const f = new FormData(e.target)
  const label = f.get('label').trim()
  if (!label) return
  const [parent, , list] = targets().find(([v]) => v === f.get('parent'))
  const badge = Number(f.get('badge'))
  list.push({ key: `new-${++added}`, label, icon: f.get('icon'), ...(badge ? { badge } : {}), ...(f.get('disabled') ? { disabled: true } : {}) })
  const openKeys = live.getProps().openKeys
  live.setProps({ items, openKeys: openKeys.includes(parent) ? openKeys : [...openKeys, parent] })
  options()
  code()
})
$('reset').onclick = () => { items = navItems(5); live.setProps({ items, selectedKey: 'overview', openKeys: [] }); options(); code() }
options()
code()
