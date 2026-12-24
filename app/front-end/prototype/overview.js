import { icon } from './icons.js'
import { bands, bandOf, vehicles, stations, proposals, demand, capacity, unitCount } from './data.js'
import { battery, freeText, isExpired, kindName, proposalActions, stationNote, timeLeft, unitLegend, units, vehicleImg } from './ui.js'

let root
let type = 'all'
const shown = () => vehicles.filter((v) => type === 'all' || v.type === type)
const open = () => proposals.filter((p) => p.status === 'pending' && !isExpired(p))

export function mountOverview(el) {
  root = el
  root.innerHTML = `
    <header class="ov-head"><h1 id="ov-title"></h1><p>Dữ liệu mẫu, cập nhật lúc 10:42 ngày 24/12/2026</p></header>
    <section class="fleet" aria-label="Mức pin của đội xe">
      <div class="fleet-bar">
        <p>Mỗi ô là một xe, xếp theo mức pin</p>
        <div class="seg" role="group" aria-label="Loại xe" id="seg"></div>
      </div>
      <div id="pack"></div>
      <div class="bands" id="bands"></div>
    </section>
    <div class="ov-cols">
      <section aria-labelledby="h-prop"><h2 id="h-prop">Đề xuất chờ duyệt</h2><div id="props"></div></section>
      <div class="ov-side">
        <section aria-labelledby="h-st"><h2 id="h-st">Trạm sắp hết chỗ</h2><div id="sts"></div></section>
        <section aria-labelledby="h-dm"><h2 id="h-dm">Nhu cầu trụ sạc 6 giờ tới</h2><div id="demand"></div></section>
      </div>
    </div>`
  root.querySelector('#seg').addEventListener('click', (e) => {
    const b = e.target.closest('button')
    if (!b) return
    type = b.dataset.type
    drawFleet()
  })
  root.querySelector('#sts').innerHTML = stationsHtml()
  new ResizeObserver(() => { if (root.offsetWidth) { drawPack(); drawDemand() } }).observe(root)
  drawFleet()
  renderProposals()
}

function drawFleet() {
  const count = (t) => vehicles.filter((v) => t === 'all' || v.type === t).length
  root.querySelector('#seg').innerHTML = [['all', 'Tất cả'], ['car', 'Ô tô'], ['bike', 'Xe máy']]
    .map(([k, l]) => `<button type="button" data-type="${k}" aria-pressed="${type === k}">${k === 'all' ? '' : `<img src="./assets/${k}.png" alt="" />`}${l} <span>${count(k)}</span></button>`).join('')
  root.querySelector('#bands').innerHTML = bands.map((b) => {
    const n = shown().filter((v) => bandOf(v.level) === b.key).length
    return `<a class="band band--${b.key}" href="#/map?tab=vehicles&band=${b.key}"><strong>${n} xe</strong><span>${b.label}</span><span>${b.hint}</span></a>`
  }).join('')
  drawPack()
}

// Viên pin: trục ngang là mức pin 0–100%, mỗi cột rộng 5%, mỗi ô là một xe.
function drawPack() {
  const box = root.querySelector('#pack')
  const width = box.clientWidth
  if (!width) return
  const cap = 10
  const inner = width - cap - 4
  const binW = inner / 20
  const perRow = binW >= 40 ? 4 : binW >= 26 ? 3 : 2
  const gap = 2
  const cell = (binW - 6) / perRow - gap
  const cellH = Math.min(cell, 12)
  const bins = Array.from({ length: 20 }, () => [])
  for (const v of shown()) bins[Math.min(19, Math.floor(v.level / 5))].push(v)
  const max = Math.max(...Array.from({ length: 20 }, (_, i) => vehicles.filter((v) => Math.min(19, Math.floor(v.level / 5)) === i).length))
  const plotH = Math.ceil(max / perRow) * (cellH + gap) + 30
  const cells = bins.flatMap((bin, b) => bin.sort((x, y) => x.level - y.level).map((v, i) => {
    const x = 2 + b * binW + 3 + (i % perRow) * (cell + gap)
    const y = plotH - 8 - (Math.floor(i / perRow) + 1) * (cellH + gap)
    return `<rect x="${x.toFixed(1)}" y="${y.toFixed(1)}" width="${cell.toFixed(1)}" height="${cellH.toFixed(1)}" rx="2" class="fill-${bandOf(v.level)}" data-v="${v.id}"/>`
  })).join('')
  const at = (pct) => 2 + (inner * pct) / 100
  const low = shown().filter((v) => v.level < 20).length
  box.innerHTML = `<svg width="${width}" height="${plotH + 26}" role="img" aria-label="Phân bố mức pin của ${shown().length} xe, ${low} xe dưới 20%">
    <rect x="1" y="1" width="${inner + 2}" height="${plotH}" rx="12" class="pack-shell"/>
    <rect x="${inner + 5}" y="${plotH / 2 - 20}" width="6" height="40" rx="3" class="pack-cap"/>
    ${[20, 40].map((p) => `<line x1="${at(p)}" x2="${at(p)}" y1="1" y2="${plotH + 1}" class="pack-line"/>`).join('')}
    ${cells}
    ${[0, 20, 40, 60, 80, 100].map((p) => `<text x="${at(p)}" y="${plotH + 20}" class="axis" text-anchor="${p === 0 ? 'start' : p === 100 ? 'end' : 'middle'}">${p}%</text>`).join('')}
    <g class="tip" id="pack-tip" visibility="hidden"><rect width="196" height="28" rx="6"/><text x="98" y="18" text-anchor="middle"></text></g>
  </svg>`
  const svg = box.firstElementChild
  const tip = svg.querySelector('#pack-tip')
  svg.addEventListener('pointermove', (e) => {
    const r = e.target.closest('[data-v]')
    svg.querySelector('.is-hot')?.classList.remove('is-hot')
    if (!r) return tip.setAttribute('visibility', 'hidden')
    const v = vehicles.find((x) => x.id === r.dataset.v)
    r.classList.add('is-hot')
    tip.querySelector('text').textContent = `${v.plate}, pin ${v.level}%`
    const x = Math.max(2, Math.min(width - 198, +r.getAttribute('x') - 98 + cell / 2))
    tip.setAttribute('transform', `translate(${x} ${Math.max(2, +r.getAttribute('y') - 34)})`)
    tip.setAttribute('visibility', 'visible')
  })
  svg.addEventListener('pointerleave', () => tip.setAttribute('visibility', 'hidden'))
  svg.addEventListener('click', (e) => {
    const r = e.target.closest('[data-v]')
    if (r) location.hash = `#/map?tab=vehicles&v=${r.dataset.v}`
  })
}

export function renderProposals() {
  if (!root) return
  const n = open().length
  const low = vehicles.filter((v) => v.level < 20).length
  root.querySelector('#ov-title').textContent = n
    ? `${low} xe dưới 20% pin, ${n} đề xuất đang chờ duyệt`
    : `${low} xe dưới 20% pin, không còn đề xuất chờ duyệt`
  const order = (p) => (p.status === 'pending' && !isExpired(p) ? 0 : 1)
  root.querySelector('#props').innerHTML = [...proposals]
    .sort((a, b) => order(a) - order(b) || a.expiresAt - b.expiresAt)
    .map((p) => `<article class="prop${order(p) ? ' prop--closed' : ''}">
      <div class="prop-pic">${p.vehicle ? vehicleImg(p.vehicle.type) : icon('battery', 'prop-icon')}</div>
      <div class="prop-main">
        <div class="prop-top">
          <h3>${p.title}</h3>
          ${order(p) ? '' : `<span class="left">còn <b data-expires="${p.id}">${timeLeft(p)}</b></span>`}
        </div>
        <p>${p.vehicle ? battery(p.vehicle.level) : ''}${p.reason}</p>
        ${p.source === 'template' ? '<p class="src">Lý do soạn theo mẫu</p>' : ''}
        ${proposalActions(p)}
      </div>
    </article>`).join('')
}

const pressure = (s) => (s.status === 'offline' ? -1 : unitCount(s, 'free') / s.units.length)
const stationsHtml = () => `${unitLegend}<ul class="st-list">${[...stations].sort((a, b) => pressure(a) - pressure(b)).slice(0, 6)
  .map((s) => `<li><a href="#/map?s=${s.id}">
    <span class="st-name">${s.name}</span><span class="st-free">${freeText(s)}</span>
    ${units(s.units)}<span class="st-note">${s.kind === 'swap' ? `${kindName(s)}, ${stationNote(s).toLowerCase()}` : stationNote(s)}</span></a></li>`).join('')}</ul>
  <a class="more" href="#/map">Xem cả ${stations.length} trạm trên bản đồ</a>`

function drawDemand() {
  const box = root.querySelector('#demand')
  const w = box.clientWidth
  if (!w) return
  const h = 150
  const top = 6
  const max = Math.max(...demand.map((d) => d.need))
  const y = (n) => top + (h - top) * (1 - n / max)
  const step = w / demand.length
  const bw = Math.min(36, step * 0.55)
  const peak = demand.reduce((a, b) => (b.need > a.need ? b : a))
  box.innerHTML = `<p class="demand-lead">${peak.hour} cần ${peak.need} trụ, thiếu ${peak.need - capacity} trụ so với ${capacity} trụ đang chạy.</p>
  <svg width="${w}" height="${h + 26}" role="img" aria-label="Số trụ cần theo giờ: ${demand.map((d) => `${d.hour} ${d.need}`).join(', ')}">
    ${demand.map((d, i) => {
      const x = i * step + (step - bw) / 2
      const over = d.need > capacity
      const base = Math.min(d.need, capacity)
      return `<g><title>${d.hour}: cần ${d.need} trụ${over ? `, thiếu ${d.need - capacity}` : ''}</title>
        <rect x="${i * step}" y="0" width="${step}" height="${h}" fill="transparent"/>
        <rect x="${x}" y="${y(base)}" width="${bw}" height="${h - y(base)}" class="fill-ok"/>
        ${over ? `<rect x="${x}" y="${y(d.need)}" width="${bw}" height="${y(capacity) - y(d.need) - 2}" rx="2" class="fill-low"/>` : ''}
        <text x="${i * step + step / 2}" y="${h - 8}" text-anchor="middle" class="val">${d.need}</text>
        <text x="${i * step + step / 2}" y="${h + 18}" text-anchor="middle" class="axis">${d.hour}</text></g>`
    }).join('')}
    <line x1="0" x2="${w}" y1="${y(capacity) - 1}" y2="${y(capacity) - 1}" class="cap-line"/>
    <line x1="0" x2="${w}" y1="${h}" y2="${h}" class="base-line"/>
  </svg>
  <ul class="legend"><li><i class="sw sw-ok"></i>Đáp ứng được</li><li><i class="sw sw-low"></i>Phần thiếu</li><li><i class="sw sw-line"></i>${capacity} trụ đang chạy</li></ul>`
}
