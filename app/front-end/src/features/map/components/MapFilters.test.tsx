import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { expect, test } from 'vitest'
import { MapFilters } from './MapFilters'
import type { LayerVisibility } from '../model/fleetLayers'

const markup = (layers: LayerVisibility) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <MapFilters query={{ vehicle: 'car' }} layers={layers} />
    </MemoryRouter>,
  )

const all: LayerVisibility = { stations: true, vehicles: true, demand: false }

test('bộ lọc mở sẵn và có nút ẩn đi', () => {
  const html = markup(all)
  expect(html).toContain('aria-expanded="true"')
  expect(html).toContain('Ẩn bộ lọc')
  expect(html).toContain('Lọc theo mức pin')
})

test('nền bộ lọc xuyên thấu để vẫn thấy bản đồ', () => {
  expect(markup(all)).toMatch(/class="[^"]*bg-white\/\d/)
})

test('tắt hết lớp thì không vẽ gì', () => {
  expect(markup({ stations: false, vehicles: false, demand: false })).toBe('')
})
