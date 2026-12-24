// Mảnh giao diện dùng chung cho Tổng quan và Bản đồ.
import { icon } from './icons.js'
import { bandOf, unitCount } from './data.js'

export const vehicleImg = (type, cls = '') =>
  `<img class="veh ${cls}" src="./assets/${type}.png" alt="${type === 'car' ? 'Ô tô điện' : 'Xe máy điện'}" />`

export const battery = (level) => `<span class="batt"><svg viewBox="0 0 30 14" class="batt-svg" aria-hidden="true">
  <rect x=".75" y=".75" width="25.5" height="12.5" rx="3" fill="none" stroke="currentColor" stroke-width="1.5"/>
  <rect x="27.6" y="4.5" width="2" height="5" rx="1" fill="currentColor"/>
  <rect x="3" y="3" width="${(21 * level) / 100}" height="8" rx="1.2" class="fill-${bandOf(level)}"/></svg><b>${level}%</b></span>`

const W = 12
const H = 16
const GAP = 3
const unitShape = (state, x) => {
  const box = `<rect x="${x + 0.75}" y=".75" width="${W - 1.5}" height="${H - 1.5}" rx="2.5" class="unit unit-${state}"/>`
  return state === 'fault' ? `${box}<path d="M${x + 3.5} 5.5l5 5m0-5l-5 5" class="unit-x"/>` : box
}
export const units = (list) =>
  `<svg class="units" width="${list.length * (W + GAP)}" height="${H}" aria-hidden="true">${list.map((u, i) => unitShape(u, i * (W + GAP))).join('')}</svg>`

export const unitNames = {
  charge: { used: 'Đang sạc', reserved: 'Đã giữ chỗ', free: 'Trống', fault: 'Hỏng' },
  swap: { used: 'Pin đang sạc', reserved: 'Đã giữ', free: 'Pin sẵn sàng', fault: 'Hỏng' },
}
export const unitLegend = `<ul class="legend">${[
  ['used', 'Đang sạc'], ['reserved', 'Đã giữ'], ['free', 'Trống hoặc pin sẵn sàng'], ['fault', 'Hỏng'],
].map(([k, l]) => `<li>${units([k])}${l}</li>`).join('')}</ul>`

export const freeText = (s) => {
  if (s.status === 'offline') return '<span class="tone-muted">Ngừng hoạt động</span>'
  const n = unitCount(s, 'free')
  if (n === 0) return '<span class="tone-danger">Hết chỗ</span>'
  return s.kind === 'swap' ? `${n} pin sẵn sàng` : `${n} trụ trống`
}
export const stationNote = (s) =>
  s.status === 'offline' ? 'Cả 8 trụ đang hỏng'
    : s.status === 'degraded' ? `${unitCount(s, 'fault')} trụ hỏng`
      : s.wait ? `Chờ khoảng ${s.wait} phút` : 'Không phải chờ'
export const kindName = (s) => (s.kind === 'swap' ? 'Tủ đổi pin' : 'Trạm sạc')

const mmss = (ms) => {
  const s = Math.max(0, Math.floor(ms / 1000))
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
}
export const isExpired = (p) => p.status === 'pending' && Date.now() >= p.expiresAt
export const timeLeft = (p) => mmss(p.expiresAt - Date.now())

export function proposalActions(p, { showMap = true } = {}) {
  if (p.status === 'approved') return `<p class="result result--ok">${icon('check')}${p.done}</p>`
  if (p.status === 'rejected') return `<p class="result">${icon('close')}Đã từ chối: ${p.note}</p>`
  if (isExpired(p)) return `<p class="result">${icon('clock')}Đề xuất đã hết hạn, không duyệt được nữa</p>`
  if (p.rejecting)
    return `<form class="reject" data-reject-form="${p.id}">
      <label for="why-${p.id}">Lý do từ chối</label>
      <textarea id="why-${p.id}" name="note" rows="2" required maxlength="200"></textarea>
      <div class="row"><button class="btn btn--danger">Từ chối đề xuất</button><button type="button" class="btn btn--ghost" data-act="cancel-reject" data-id="${p.id}">Quay lại</button></div>
    </form>`
  return `<div class="row">
    <button type="button" class="btn btn--primary" data-act="approve" data-id="${p.id}">${p.approve}</button>
    <button type="button" class="btn" data-act="reject" data-id="${p.id}">Từ chối</button>
    ${showMap ? `<a class="btn btn--ghost" href="#/map?p=${p.id}">${icon('pin')}Xem trên bản đồ</a>` : ''}
  </div>`
}
