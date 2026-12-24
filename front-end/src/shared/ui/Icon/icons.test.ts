import { expect, it } from 'vitest'
import sprite from './icons.svg?raw'
import { iconNames } from './names'

it('mọi tên icon đều có hình trong sprite, và không có hình thừa', () => {
  const ids = [...sprite.matchAll(/<symbol id="([^"]+)"/g)].map((m) => m[1])
  expect(ids.sort()).toEqual([...iconNames].sort())
})
