import sprite from './icons.svg?raw'
import type { IconName } from './names'

/** Nét vẽ của icon trong khung 20 x 20, để vẽ lên canvas. */
export const iconPath = (name: IconName) =>
  new RegExp(`<symbol id="${name}"[^>]*>.*? d="([^"]+)"`).exec(sprite)?.[1] ?? ''
