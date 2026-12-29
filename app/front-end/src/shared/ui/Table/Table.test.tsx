import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { tableColumnHelper, type TableColumn } from './columns'
import { Table } from './Table'

type Row = { id: string; name: string }

const helper = tableColumnHelper<Row>()
const columns: TableColumn<Row>[] = [
  helper.accessor('name', { header: 'Tên', meta: { sortBy: 'name' } }),
]

const rowsOf = (count: number, from = 0) =>
  Array.from({ length: count }, (_, i) => ({ id: `r${from + i}`, name: `Dòng ${from + i}` }))

const render = (props: Partial<Parameters<typeof Table<Row>>[0]> = {}) =>
  renderToStaticMarkup(
    <MemoryRouter>
      <Table
        columns={columns}
        rows={rowsOf(3)}
        rowKey={(row) => row.id}
        page={1}
        pageSize={20}
        total={3}
        pageLink={(page) => `?page=${page}`}
        {...props}
      />
    </MemoryRouter>,
  )

describe('Table', () => {
  // Ô STT là ô duy nhất mang class `w-12 text-muted`, nên bám vào đó cho khỏi
  // khớp nhầm số trang trong thanh phân trang.
  const sttCells = (html: string) =>
    [...html.matchAll(/w-12 text-muted">([^<]*)</g)].map((m) => m[1])

  it('mặc định có cột STT, đánh số từ 1', () => {
    const html = render()
    expect(html).toContain('STT')
    expect(sttCells(html)).toEqual(['1', '2', '3'])
  })

  it('STT đếm tiếp theo trang, không đếm lại từ 1', () => {
    const html = render({ rows: rowsOf(3, 20), page: 2, total: 45 })
    expect(sttCells(html)).toEqual(['21', '22', '23'])
  })

  it('noIndex thì không có cột STT', () => {
    expect(render({ noIndex: true })).not.toContain('STT')
  })

  it('không có dòng nào thì hiện chữ trống và không hiện dòng nào', () => {
    const html = render({ rows: [], total: 0, empty: 'Chưa có kịch bản' })
    expect(html).toContain('Chưa có kịch bản')
    expect(html).toContain('Không có dòng nào')
  })

  it('một trang thì không hiện nút chuyển trang', () => {
    const html = render()
    expect(html).toContain('1–3 trên 3')
    expect(html).not.toContain('Trang sau')
  })

  it('nhiều trang thì có nút chuyển trang và đánh dấu trang hiện tại', () => {
    const html = render({ rows: rowsOf(20), total: 45, page: 2 })
    expect(html).toContain('aria-label="Trang trước"')
    expect(html).toContain('aria-label="Trang sau"')
    expect(html).toContain('aria-current="page"')
    expect(html).toContain('21–40 trên 45')
  })

  it('cột khai meta.sortBy thì tiêu đề thành link đổi chiều sắp xếp', () => {
    const html = render({
      sort: { by: 'name', dir: 'asc', link: (by, dir) => `?sort_by=${by}&sort_dir=${dir}` },
    })
    expect(html).toContain('sort_by=name&amp;sort_dir=desc')
    expect(html).toContain('aria-sort="ascending"')
  })

  it('không truyền sort thì tiêu đề chỉ là chữ, không phải link', () => {
    expect(render()).not.toContain('sort_by=')
  })
})
