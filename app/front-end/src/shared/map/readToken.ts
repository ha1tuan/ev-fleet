/** MapLibre không hiểu var(...), nên đọc giá trị thật của token. */
export const readToken = (name: `--color-${string}`) =>
  getComputedStyle(document.documentElement).getPropertyValue(name).trim()
