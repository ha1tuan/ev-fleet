/** Dấu ba chấm giữa hai cụm số trang. */
export const GAP = 'gap'

export type PageItem = number | typeof GAP

/**
 * Các số trang cần hiện: luôn có trang đầu, trang cuối, trang hiện tại và `around` trang
 * mỗi bên. Chỗ bị cắt thành `GAP`. Hai `GAP` liền nhau hoặc `GAP` thay cho đúng một trang
 * thì trả lại số trang đó, vì "…" rộng bằng một ô mà lại bấm không được.
 */
export function pageNumbers(page: number, pageCount: number, around = 1): PageItem[] {
  if (pageCount <= 0) return []
  const current = Math.min(Math.max(page, 1), pageCount)
  // Bề rộng tối đa của thanh: đầu, …, (around) trang, trang hiện tại, (around) trang, …, cuối.
  // Ít hơn chừng đó thì hiện hết, vì cắt bớt cũng không hẹp hơn mà lại bấm được ít trang hơn.
  const maxPlain = 2 * around + 5
  if (pageCount <= maxPlain) {
    return Array.from({ length: pageCount }, (_, i) => i + 1)
  }
  const wanted = new Set<number>([1, pageCount])
  for (let i = current - around; i <= current + around; i += 1) {
    if (i >= 1 && i <= pageCount) wanted.add(i)
  }

  const items: PageItem[] = []
  let previous = 0
  for (const number of [...wanted].sort((a, b) => a - b)) {
    if (previous && number - previous === 2) items.push(previous + 1)
    else if (previous && number - previous > 2) items.push(GAP)
    items.push(number)
    previous = number
  }
  return items
}

/** Số trang cuối, ít nhất là 1 để bảng rỗng vẫn hiện "Trang 1 / 1". */
export const lastPageOf = (total: number, pageSize: number) =>
  Math.max(1, Math.ceil(total / Math.max(1, pageSize)))

/** Số thứ tự của dòng đầu tiên trên trang, đếm từ 1. */
export const rowOffsetOf = (page: number, pageSize: number) => (Math.max(1, page) - 1) * pageSize
