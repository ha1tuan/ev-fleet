import { createSidebar } from './sidebar.js'
import { icon } from './icons.js'
import { navItems } from './nav-items.js'
import { proposals } from './data.js'
import { isExpired, timeLeft } from './ui.js'
import { mountOverview, renderProposals } from './overview.js'
import { renderMapPanel, showMap } from './map.js'

const $ = (id) => document.getElementById(id)
const pending = () => proposals.filter((p) => p.status === 'pending' && !isExpired(p)).length

const sidebar = createSidebar($('sidebar'), {
  brand: { icon: 'car', title: 'EV Fleet', subtitle: 'Điều hành Hà Nội' },
  items: navItems(pending()),
  selectedKey: 'overview',
  collapsed: innerWidth >= 794 && innerWidth < 1240,
  onSelect: (key) => { location.hash = `#/${key}`; drawer(false) },
})

function drawer(open) {
  document.body.classList.toggle('menu-open', open)
  $('scrim').hidden = !open
  if (open) sidebar.setProps({ collapsed: false })
}
$('open-menu').innerHTML = icon('menu')
$('open-menu').onclick = () => drawer(true)
$('scrim').onclick = () => drawer(false)
addEventListener('keydown', (e) => e.key === 'Escape' && drawer(false))

const labels = {}
const collect = (items) => items.forEach((i) => { if (i.key) labels[i.key] = i.label; collect(i.children ?? []) })
collect(navItems(0))

mountOverview($('view-overview'))

function route() {
  const [path, query = ''] = location.hash.replace(/^#\/?/, '').split('?')
  const key = path || 'overview'
  const view = key === 'overview' || key === 'map' ? key : 'other'
  for (const v of ['overview', 'map', 'other']) $(`view-${v}`).hidden = v !== view
  if (sidebar.getProps().selectedKey !== key) sidebar.setProps({ selectedKey: key })
  if (view === 'overview') renderProposals()
  if (view === 'map') showMap($('view-map'), new URLSearchParams(query))
  if (view === 'other')
    $('view-other').innerHTML = `<h1>${labels[key] ?? 'Không có màn hình này'}</h1><p>Màn hình này chưa có trong bản prototype. Hiện mới có Tổng quan và Bản đồ.</p><a class="btn" href="#/overview">Về Tổng quan</a>`
}
addEventListener('hashchange', route)

function refresh() {
  sidebar.setProps({ items: navItems(pending()) })
  renderProposals()
  renderMapPanel()
}

let toastTimer
function toast(text) {
  $('toast').textContent = text
  $('toast').hidden = false
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { $('toast').hidden = true }, 4000)
}

document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-act]')
  if (!b) return
  const p = proposals.find((x) => x.id === b.dataset.id)
  if (b.dataset.act === 'approve') {
    // Đề xuất có thể vừa hết hạn trong lúc đang xem.
    if (isExpired(p)) toast('Đề xuất đã hết hạn, không duyệt được nữa')
    else { p.status = 'approved'; toast(p.done) }
  }
  if (b.dataset.act === 'reject') p.rejecting = true
  if (b.dataset.act === 'cancel-reject') p.rejecting = false
  refresh()
  if (b.dataset.act === 'reject') [...document.querySelectorAll(`#why-${p.id}`)].find((t) => t.checkVisibility())?.focus()
})
document.addEventListener('submit', (e) => {
  const id = e.target.dataset.rejectForm
  if (!id) return
  e.preventDefault()
  const note = new FormData(e.target).get('note').trim().replace(/[<>&]/g, '')
  if (!note) return
  Object.assign(proposals.find((x) => x.id === id), { status: 'rejected', rejecting: false, note })
  toast('Đã từ chối đề xuất')
  refresh()
})

let lastPending = pending()
setInterval(() => {
  for (const el of document.querySelectorAll('[data-expires]'))
    el.textContent = timeLeft(proposals.find((p) => p.id === el.dataset.expires))
  if (pending() !== lastPending) refresh()
  lastPending = pending()
}, 1000)

route()
