import { icon } from './icons.js'
import { bandOf, bands, distanceKm, proposals, stationById, stations, unitCount, vehicles } from './data.js'
import { battery, freeText, isExpired, kindName, proposalActions, stationNote, timeLeft, unitLegend, unitNames, units, vehicleImg } from './ui.js'

const TILES = 'http://localhost:8080'
const token = (n) => getComputedStyle(document.documentElement).getPropertyValue(n).trim()

let root
let map
let gl
let params = new URLSearchParams()
let query = ''
let markers = {}
let framed = false
const layers = { stations: true, vehicles: true, demand: false }

const go = (next) => { location.hash = `#/map${next ? `?${next}` : ''}` }
const current = () => {
  const p = proposals.find((x) => x.id === params.get('p'))
  return {
    proposal: p,
    station: stationById[params.get('s')],
    vehicle: vehicles.find((v) => v.id === params.get('v')),
  }
}

export function showMap(el, next) {
  params = next
  if (!root) {
    root = el
    root.innerHTML = `
      <div id="map" class="map-canvas"></div>
      <div class="map-error" id="map-error" hidden>
        <h2>Không tải được nền bản đồ</h2>
        <p>Kiểm tra TileServer ở ${TILES} đang chạy rồi thử lại. Danh sách trạm và xe vẫn dùng được.</p>
        <button type="button" class="btn btn--primary" id="map-retry">Thử lại</button>
      </div>
      <div class="map-panel" id="panel"></div>
      <div class="map-tools">
        <div class="layers" role="group" aria-label="Lớp hiển thị" id="layers"></div>
        <div class="zoom"><button type="button" class="icon-btn" data-zoom="1" aria-label="Phóng to">${icon('plus')}</button><button type="button" class="icon-btn" data-zoom="-1" aria-label="Thu nhỏ">${icon('minus')}</button></div>
      </div>
      <div class="map-legend" id="legend"></div>`
    root.addEventListener('click', onClick)
    root.addEventListener('input', (e) => { if (e.target.id === 'q') { query = e.target.value; renderList(); syncMap() } })
    root.querySelector('#map-retry').onclick = () => initMap()
    initMap()
  }
  renderMapPanel()
  drawLayerButtons()
  map?.resize()
  focusSelection()
}

function onClick(e) {
  const z = e.target.closest('[data-zoom]')
  if (z) return map?.easeTo({ zoom: map.getZoom() + Number(z.dataset.zoom) })
  const l = e.target.closest('[data-layer]')
  if (l) {
    layers[l.dataset.layer] = !layers[l.dataset.layer]
    drawLayerButtons()
    syncMap()
  }
}

const drawLayerButtons = () => {
  root.querySelector('#layers').innerHTML = [['stations', 'Trạm', 'station'], ['vehicles', 'Xe', 'car'], ['demand', 'Nhu cầu', 'chart']]
    .map(([k, l, i]) => `<button type="button" data-layer="${k}" aria-pressed="${layers[k]}">${icon(i)}${l}</button>`).join('')
  root.querySelector('#legend').innerHTML = `
    ${layers.vehicles ? `<div><p>Mức pin của xe</p><ul>${bands.map((b) => `<li><i class="dot dot-${b.key}"></i>${b.label}</li>`).join('')}</ul></div>` : ''}
    ${layers.stations ? '<div><p>Số trên trạm là số chỗ còn trống</p></div>' : ''}
    ${layers.demand ? '<div><p>Nhu cầu sạc 1 giờ tới</p><div class="heat"><span>Thấp</span><i class="h1"></i><i class="h2"></i><i class="h3"></i><i class="h4"></i><i class="h5"></i><span>Cao</span></div></div>' : ''}`
}

/* ---------- Khung bên trái ---------- */

export function renderMapPanel() {
  if (!root) return
  const { proposal, station, vehicle } = current()
  const panel = root.querySelector('#panel')
  if (proposal) panel.innerHTML = proposalPanel(proposal)
  else if (station) panel.innerHTML = stationPanel(station)
  else if (vehicle) panel.innerHTML = vehiclePanel(vehicle)
  else {
    const tab = params.get('tab') === 'vehicles' ? 'vehicles' : 'stations'
    const band = params.get('band')
    panel.innerHTML = `
      <div class="panel-head">
        <label class="search">${icon('search')}<input id="q" type="search" placeholder="${tab === 'vehicles' ? 'Tìm biển số' : 'Tìm trạm'}" aria-label="${tab === 'vehicles' ? 'Tìm biển số' : 'Tìm trạm'}" value="${query.replace(/"/g, '&quot;')}" /></label>
        <div class="tabs"><a href="#/map" ${tab === 'stations' ? 'aria-current="true"' : ''}>Trạm ${stations.length}</a><a href="#/map?tab=vehicles" ${tab === 'vehicles' ? 'aria-current="true"' : ''}>Xe ${vehicles.length}</a></div>
        ${tab === 'vehicles' ? `<div class="chips">${bands.map((b) => `<a href="#/map?tab=vehicles${band === b.key ? '' : `&band=${b.key}`}" ${band === b.key ? 'aria-current="true"' : ''}><i class="dot dot-${b.key}"></i>${b.label}</a>`).join('')}</div>` : unitLegend}
      </div>
      <div class="panel-list" id="list"></div>`
    renderList()
  }
}

const match = (s) => s.toLowerCase().includes(query.trim().toLowerCase())
const visibleVehicles = () => {
  const band = params.get('band')
  const inList = params.get('tab') === 'vehicles'
  return vehicles.filter((v) => (!band || bandOf(v.level) === band) && (!inList || match(v.plate)))
}

function renderList() {
  const list = root.querySelector('#list')
  if (!list) return
  let html
  if (params.get('tab') === 'vehicles') {
    const all = visibleVehicles().sort((a, b) => a.level - b.level)
    html = all.slice(0, 60).map((v) => `<li><a class="v-row" href="#/map?tab=vehicles&v=${v.id}">${vehicleImg(v.type)}<span><b>${v.plate}</b><small>${v.activity}</small></span>${battery(v.level)}</a></li>`).join('')
    if (all.length > 60) html += `<li class="list-note">Đang hiện 60 xe ít pin nhất trong ${all.length} xe</li>`
  } else {
    html = stations.filter((s) => match(s.name)).sort((a, b) => unitCount(a, 'free') - unitCount(b, 'free'))
      .map((s) => `<li><a class="s-row" href="#/map?s=${s.id}"><span class="st-name">${s.name}</span><span class="st-free">${freeText(s)}</span>${units(s.units)}<span class="st-note">${kindName(s)}</span></a></li>`).join('')
  }
  list.innerHTML = html ? `<ul>${html}</ul>` : '<p class="empty">Không có kết quả khớp. Xóa bớt chữ trong ô tìm hoặc bỏ bộ lọc.</p>'
}

const back = (tab) => `<a class="back" href="#/map${tab === 'vehicles' ? '?tab=vehicles' : ''}">${icon('arrowLeft')}${tab === 'vehicles' ? 'Danh sách xe' : 'Danh sách trạm'}</a>`
const relatedTo = (test) => proposals.filter((p) => p.status === 'pending' && !isExpired(p) && test(p))
const relatedLinks = (list) => (list.length ? `<h3>Đề xuất chờ duyệt</h3><ul class="links">${list.map((p) => `<li><a href="#/map?p=${p.id}">${icon('sparkle')}${p.title}</a></li>`).join('')}</ul>` : '')

const stationPanel = (s) => `<div class="detail">${back('stations')}
  <h2>${s.name}</h2><p class="sub">${kindName(s)}, ${stationNote(s).toLowerCase()}</p>
  <div class="big-units">${units(s.units)}</div>
  <dl>${['used', 'reserved', 'free', 'fault'].filter((k) => unitCount(s, k)).map((k) => `<div><dt>${units([k])}${unitNames[s.kind][k]}</dt><dd>${unitCount(s, k)}</dd></div>`).join('')}</dl>
  ${relatedLinks(relatedTo((p) => p.to === s || p.from === s))}
  <h3>Xe gần nhất dưới 40% pin</h3>
  <ul>${vehicles.filter((v) => v.level < 40).map((v) => ({ v, d: distanceKm(v, s) })).sort((a, b) => a.d - b.d).slice(0, 4)
    .map(({ v, d }) => `<li><a class="v-row" href="#/map?tab=vehicles&v=${v.id}">${vehicleImg(v.type)}<span><b>${v.plate}</b><small>Cách ${d.toFixed(1).replace('.', ',')} km</small></span>${battery(v.level)}</a></li>`).join('')}</ul></div>`

const vehiclePanel = (v) => `<div class="detail">${back('vehicles')}
  <div class="v-hero">${vehicleImg(v.type, 'veh--big')}<div><h2>${v.plate}</h2><p class="sub">${v.activity}</p></div></div>
  <dl><div><dt>Mức pin</dt><dd>${battery(v.level)}</dd></div><div><dt>Còn đi được</dt><dd>khoảng ${v.rangeKm} km</dd></div></dl>
  ${relatedLinks(relatedTo((p) => p.vehicle === v))}
  <h3>Trạm gần nhất còn chỗ</h3>
  <ul>${stations.filter((s) => unitCount(s, 'free') && (s.kind === 'swap') === (v.type === 'bike')).map((s) => ({ s, d: distanceKm(v, s) })).sort((a, b) => a.d - b.d).slice(0, 3)
    .map(({ s, d }) => `<li><a class="s-row" href="#/map?s=${s.id}"><span class="st-name">${s.name}</span><span class="st-free">${freeText(s)}</span>${units(s.units)}<span class="st-note">Cách ${d.toFixed(1).replace('.', ',')} km</span></a></li>`).join('')}</ul></div>`

const proposalPanel = (p) => `<div class="detail">${back('stations')}
  ${p.vehicle ? `<div class="v-hero">${vehicleImg(p.vehicle.type, 'veh--big')}${battery(p.vehicle.level)}</div>` : ''}
  <h2>${p.title}</h2>
  ${p.status === 'pending' && !isExpired(p) ? `<p class="left">còn <b data-expires="${p.id}">${timeLeft(p)}</b></p>` : ''}
  <p>${p.reason}</p>${p.source === 'template' ? '<p class="src">Lý do soạn theo mẫu</p>' : ''}
  ${proposalActions(p, { showMap: false })}
  <h3>Trạm đến</h3>
  <ul><li><a class="s-row" href="#/map?s=${p.to.id}"><span class="st-name">${p.to.name}</span><span class="st-free">${freeText(p.to)}</span>${units(p.to.units)}<span class="st-note">${kindName(p.to)}</span></a></li></ul>
  <p class="src">Đường nét đứt là đường thẳng, chưa phải lộ trình thật.</p></div>`

/* ---------- Bản đồ ---------- */

// Đổi màu nền ngay lúc chạy cho hợp bảng màu; không sửa style.json trên TileServer.
function tint(style) {
  const paint = {
    background: { 'background-color': '#f3f6f7' },
    water: { 'fill-color': '#c9e6ea' },
    park: { 'fill-color': '#e2efe3' },
    building: { 'fill-color': '#e8ecee', 'fill-outline-color': '#dde3e6' },
    road_minor: { 'line-color': '#ffffff', 'line-width': ['interpolate', ['linear'], ['zoom'], 11, 0.4, 14, 2, 17, 8] },
    road_secondary: { 'line-color': '#ffffff', 'line-width': ['interpolate', ['linear'], ['zoom'], 10, 0.8, 14, 4, 17, 14] },
    road_primary: { 'line-color': '#d3dde1', 'line-width': ['interpolate', ['linear'], ['zoom'], 9, 0.8, 12, 2, 14, 5, 17, 18] },
    road_label: { 'text-color': '#6b7280', 'text-halo-color': '#ffffff' },
    place_label: { 'text-color': '#374151', 'text-halo-color': '#f3f6f7' },
  }
  for (const l of style.layers) Object.assign(l.paint, paint[l.id])
  return style
}

async function initMap() {
  const err = root.querySelector('#map-error')
  err.hidden = true
  try {
    if (!document.getElementById('gl-css')) {
      const link = Object.assign(document.createElement('link'), { id: 'gl-css', rel: 'stylesheet', href: `${TILES}/maplibre-gl.css` })
      document.head.append(link)
    }
    const res = await fetch(`${TILES}/styles/hanoi-basic/style.json`)
    if (!res.ok) throw new Error(String(res.status))
    const style = tint(await res.json())
    gl = await import(/* @vite-ignore */ `${TILES}/maplibre-gl.mjs`)
    map = new gl.Map({
      container: root.querySelector('#map'), style, center: [105.834, 21.018], zoom: 12.1, minZoom: 9.5, maxZoom: 17,
      maxBounds: [[105.2, 20.5], [106.1, 21.45]], attributionControl: false, dragRotate: false,
    })
    window.__map = map // chỉ để kiểm tra prototype
    map.addControl(new gl.AttributionControl({ compact: false }), 'bottom-right')
    map.on('load', addLayers)
  } catch {
    map = undefined
    err.hidden = false
  }
}

const vehicleData = () => ({
  type: 'FeatureCollection',
  features: visibleVehicles().map((v) => ({ type: 'Feature', geometry: { type: 'Point', coordinates: [v.lng, v.lat] }, properties: { id: v.id, band: bandOf(v.level), sort: -v.level } })),
})

// Lưới lục giác minh họa; bản thật dùng ô H3 từ backend.
function hexGrid() {
  const r = 0.0062
  const kx = 1.07
  const features = []
  for (let row = 0, lat = 20.955; lat < 21.09; row++, lat += r * 1.5)
    for (let lng = 105.725 + (row % 2) * r * kx * 0.866; lng < 105.945; lng += r * kx * 1.732) {
      const c = { lat, lng }
      const score = vehicles.reduce((n, v) => n + Math.exp(-((distanceKm(v, c) / 1.1) ** 2)) * (v.level < 40 ? 1.6 : 0.5), 0)
      if (score < 1.2) continue
      const ring = Array.from({ length: 7 }, (_, i) => {
        const a = (Math.PI / 3) * i + Math.PI / 6
        return [lng + r * kx * Math.cos(a), lat + r * Math.sin(a)]
      })
      features.push({ type: 'Feature', geometry: { type: 'Polygon', coordinates: [ring] }, properties: { step: score < 3 ? 1 : score < 6 ? 2 : score < 9 ? 3 : score < 12 ? 4 : 5 } })
    }
  return { type: 'FeatureCollection', features }
}

function addLayers() {
  const color = ['match', ['get', 'band'], 'low', token('--color-low'), 'mid', token('--color-mid'), token('--color-primary')]
  map.addSource('hex', { type: 'geojson', data: hexGrid() })
  map.addLayer({ id: 'hex', type: 'fill', source: 'hex', layout: { visibility: 'none' }, paint: { 'fill-color': ['match', ['get', 'step'], ...[1, 2, 3, 4].flatMap((i) => [i, token(`--heat-${i}`)]), token('--heat-5')], 'fill-opacity': 0.55, 'fill-outline-color': '#ffffff' } }, 'road_label')
  map.addSource('link', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } })
  map.addLayer({ id: 'link', type: 'line', source: 'link', layout: { 'line-cap': 'round' }, paint: { 'line-color': token('--color-accent-fg'), 'line-width': 3, 'line-dasharray': [0.2, 2] } })
  map.addSource('veh', { type: 'geojson', data: vehicleData() })
  map.addLayer({ id: 'veh', type: 'circle', source: 'veh', layout: { 'circle-sort-key': ['get', 'sort'] }, paint: {
    'circle-color': color, 'circle-stroke-color': '#ffffff',
    'circle-radius': ['interpolate', ['linear'], ['zoom'], 10, ['match', ['get', 'band'], 'low', 4.5, 3], 13, ['match', ['get', 'band'], 'low', 7, 5], 16, 9],
    'circle-stroke-width': ['interpolate', ['linear'], ['zoom'], 10, 0.8, 13, 1.5],
  } })
  map.addLayer({ id: 'veh-sel', type: 'circle', source: 'veh', filter: ['==', ['get', 'id'], ''], paint: { 'circle-color': color, 'circle-radius': 10, 'circle-stroke-width': 4, 'circle-stroke-color': token('--color-heading') } })
  map.on('click', 'veh', (e) => go(`tab=vehicles&v=${e.features[0].properties.id}`))
  map.on('mouseenter', 'veh', () => { map.getCanvas().style.cursor = 'pointer' })
  map.on('mouseleave', 'veh', () => { map.getCanvas().style.cursor = '' })

  for (const s of stations) {
    const free = unitCount(s, 'free')
    const state = s.status === 'offline' ? 'off' : free === 0 ? 'full' : 'open'
    const el = document.createElement('a')
    el.href = `#/map?s=${s.id}`
    el.className = `pin pin--${state}`
    el.title = s.name
    el.setAttribute('aria-label', `${s.name}, ${state === 'off' ? 'ngừng hoạt động' : `còn ${free} chỗ`}`)
    el.innerHTML = `${icon(s.kind === 'swap' ? 'battery' : 'station')}<b>${state === 'off' ? 'Ngừng' : free}</b>`
    markers[s.id] = new gl.Marker({ element: el, anchor: 'bottom' }).setLngLat([s.lng, s.lat]).addTo(map)
  }
  syncMap()
  focusSelection()
}

function syncMap() {
  if (!map?.getLayer('veh-sel')) return
  const { proposal, station, vehicle } = current()
  const v = proposal?.vehicle ?? vehicle
  map.getSource('veh').setData(vehicleData())
  map.setLayoutProperty('veh', 'visibility', layers.vehicles ? 'visible' : 'none')
  map.setLayoutProperty('hex', 'visibility', layers.demand ? 'visible' : 'none')
  map.setFilter('veh-sel', ['==', ['get', 'id'], v?.id ?? ''])
  // Khi xem một đề xuất, làm mờ xe khác để thấy rõ xe và trạm liên quan.
  map.setPaintProperty('veh', 'circle-opacity', proposal ? 0.3 : 1)
  map.setPaintProperty('veh', 'circle-stroke-opacity', proposal ? 0.3 : 1)
  const from = proposal?.vehicle ?? proposal?.from
  map.getSource('link').setData({ type: 'FeatureCollection', features: from ? [{ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: [[from.lng, from.lat], [proposal.to.lng, proposal.to.lat]] } }] : [] })
  for (const [id, m] of Object.entries(markers)) {
    const c = m.getElement().classList
    const on = station?.id === id || proposal?.to.id === id || proposal?.from?.id === id
    c.toggle('pin--on', on)
    c.toggle('pin--dim', Boolean(proposal) && !on)
    c.toggle('pin--hidden', !layers.stations && !on)
  }
}

function focusSelection() {
  if (!map?.getLayer('veh-sel')) return
  syncMap()
  const { proposal, station, vehicle } = current()
  const wide = root.clientWidth > 794
  const padding = wide ? { left: 450, top: 90, right: 80, bottom: 90 } : { left: 40, top: 70, right: 40, bottom: root.clientHeight * 0.5 }
  const duration = matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 700
  if (proposal) {
    const a = proposal.vehicle ?? proposal.from
    const b = proposal.to
    map.fitBounds([[Math.min(a.lng, b.lng), Math.min(a.lat, b.lat)], [Math.max(a.lng, b.lng), Math.max(a.lat, b.lat)]], { padding, maxZoom: 14.5, duration })
  } else if (station || vehicle) {
    const t = station ?? vehicle
    map.easeTo({ center: [t.lng, t.lat], zoom: Math.max(map.getZoom(), 14), padding, duration })
  } else if (!framed) {
    // Lần mở đầu: thấy đủ mọi trạm, không trạm nào bị khung bên trái che.
    const lng = stations.map((s) => s.lng)
    const lat = stations.map((s) => s.lat)
    map.fitBounds([[Math.min(...lng), Math.min(...lat)], [Math.max(...lng), Math.max(...lat)]], { padding: wide ? { ...padding, left: 420, right: 60 } : padding, duration: 0 })
  }
  framed = true
}
