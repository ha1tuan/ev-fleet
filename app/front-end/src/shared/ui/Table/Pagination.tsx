import clsx from 'clsx'
import { Link } from 'react-router'
import { formatNumber } from '@/shared/lib/format'
import { Icon } from '@/shared/ui/Icon'
import { GAP, lastPageOf, pageNumbers } from './pageNumbers'

type Props = {
  page: number
  pageSize: number
  total: number
  /** Đường dẫn của một trang; trang nằm trên URL nên mỗi trang là một link gửi được. */
  pageLink: (page: number) => string
  className?: string
}

const cell =
  'inline-flex min-h-9 min-w-9 items-center justify-center rounded-lg px-2 text-sm font-semibold'
const link = 'border border-line-strong bg-white text-ink-soft hover:bg-hover'
const disabled = 'border border-line bg-line text-muted'

/** Thanh phân trang. Một trang duy nhất thì chỉ hiện dòng đếm, không hiện nút. */
export function Pagination({ page, pageSize, total, pageLink, className }: Props) {
  const lastPage = lastPageOf(total, pageSize)
  const current = Math.min(Math.max(page, 1), lastPage)
  const first = total === 0 ? 0 : (current - 1) * pageSize + 1
  const last = Math.min(current * pageSize, total)

  return (
    <nav aria-label="Phân trang" className={clsx('flex flex-wrap items-center gap-3', className)}>
      <p className="text-sm text-muted">
        {total === 0
          ? 'Không có dòng nào'
          : `${formatNumber(first)}–${formatNumber(last)} trên ${formatNumber(total)}`}
      </p>

      {lastPage > 1 && (
        <ul className="ml-auto flex items-center gap-1">
          <li>
            {current > 1 ? (
              <Link to={pageLink(current - 1)} aria-label="Trang trước" className={clsx(cell, link)}>
                <Icon name="arrowLeft" className="size-4" />
              </Link>
            ) : (
              <span aria-hidden="true" className={clsx(cell, disabled)}>
                <Icon name="arrowLeft" className="size-4" />
              </span>
            )}
          </li>

          {pageNumbers(current, lastPage).map((item, index) =>
            item === GAP ? (
              // Vị trí là khóa duy nhất ở đây: dấu ba chấm không có số của riêng nó.
              <li key={`gap-${index}`} aria-hidden="true" className="px-1 text-muted">
                …
              </li>
            ) : (
              <li key={item}>
                {item === current ? (
                  <span aria-current="page" className={clsx(cell, 'bg-tint text-action')}>
                    {item}
                  </span>
                ) : (
                  <Link to={pageLink(item)} aria-label={`Trang ${item}`} className={clsx(cell, link)}>
                    {item}
                  </Link>
                )}
              </li>
            ),
          )}

          <li>
            {current < lastPage ? (
              <Link to={pageLink(current + 1)} aria-label="Trang sau" className={clsx(cell, link)}>
                <Icon name="arrowLeft" className="size-4 rotate-180" />
              </Link>
            ) : (
              <span aria-hidden="true" className={clsx(cell, disabled)}>
                <Icon name="arrowLeft" className="size-4 rotate-180" />
              </span>
            )}
          </li>
        </ul>
      )}
    </nav>
  )
}
