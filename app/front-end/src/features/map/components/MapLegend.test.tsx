import { renderToStaticMarkup } from 'react-dom/server'
import { expect, test } from 'vitest'
import { MapLegend } from './MapLegend'

/** Phần chỉ hiện trên màn hình hẹp, nơi khung chú giải bị ẩn. */
const narrowPart = (stations: boolean) =>
  /<p class="[^"]*md:hidden[^"]*">([^<]*)/.exec(
    renderToStaticMarkup(<MapLegend layers={{ stations, vehicles: true, demand: false }} />),
  )?.[1]

test('màn hình hẹp vẫn ghi số trên trạm là số mô phỏng', () => {
  expect(narrowPart(true)).toContain('mô phỏng')
})

test('tắt lớp trạm thì không còn ghi chú số mô phỏng', () => {
  expect(narrowPart(false)).toBeUndefined()
})
