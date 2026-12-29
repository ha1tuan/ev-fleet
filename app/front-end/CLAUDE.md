# CLAUDE.md

> Đã có khung chung, trang **Tổng quan** (`/`), **Bản đồ** (`/map`: ghim trạm, xe và nhu cầu, khung lọc ẩn hiện được lọc trạm theo chỗ trống và xe theo mức pin; không có khung chi tiết), ba trang quản lý trạm (`/stations/car`, `/stations/motorbike`, `/stations/swap`: bảng, thêm, sửa, xóa mềm, đổi trạng thái đóng/mở, hộp thoại chi tiết) và trang **Kịch bản** (`/scenarios`: bảng, thêm, sửa, bật tắt, xóa cứng, hộp thoại chi tiết kèm bảng sự kiện và form sự kiện). Trạm, kịch bản, phường và danh mục lấy từ API, còn xe, đề xuất và nhu cầu là **dữ liệu mẫu** trong `src/mocks/`. Các mục khác trong menu mở trang báo chưa làm. Mục có dấu (đề xuất) là chưa chốt, đổi được. Khi code khác file này thì tin code và sửa lại file.

## 1. Tổng quan

Web điều hành EV Fleet AI Ops: người vận hành theo dõi pin xe và trạm, xem đề xuất do AI soạn rồi duyệt hoặc từ chối; nhân viên phân tích (DA) xem dự báo, đánh giá trạm và chỉnh ngưỡng. Màn hình máy tính, chữ tiếng Việt. App tài xế không nằm trong repo này (đề xuất).

```
src/
  main.tsx                 gắn RouterProvider, import app/global.css
  app/                     router.tsx, navItems.ts (menu), layout chung, trang lỗi
    global.css             style global duy nhất: Tailwind, token, style thẻ gốc
  features/
    proposals/
      components/          trang và component chỉ feature này dùng
      api/                 hàm gọi endpoint của feature, có kiểu
      model/               kiểu nghiệp vụ, loader, hook trạng thái, luật hiển thị
      index.ts             những gì feature cho bên ngoài dùng
    ...
  shared/
    ui/<Tên>/              component nền của hệ thiết kế: Button, Icon, LoadError, Modal, RowAction, Sidebar, Table, Toast
    api/                   client.ts (axios), errors.ts (ApiError), result.ts (Result)
    lib/                   hàm thật sự dùng chung: định dạng giờ, số, useResult (tải lại theo giờ)
    map/                   useBaseMap (tạo bản đồ nền), tintStyle (đổi màu nền), readToken
  mocks/                   dữ liệu mẫu, chỉ features/*/api được import; xóa khi có API thật
```

Tên feature (đề xuất, theo hợp đồng API): `account` (tài khoản đang dùng), `categories` (danh mục dùng chung, cho nhãn của bộ lọc), `wards` (xã, phường của Hà Nội, cho ô chọn vùng), `overview`, `map`, `proposals` (gồm cảnh báo), `vehicles`, `stations`, `incidents`, `reservations`, `demand`, `scorecards`, `thresholds`, `planning`, `scenarios`, `decisions`. Chỉ tạo khi bắt đầu làm feature đó, không tạo thư mục rỗng.

**Hướng import:** `app` → `features` → `shared`, không đi ngược.
- Từ ngoài feature chỉ import qua `index.ts`: `@/features/proposals`, không phải `@/features/proposals/api/...`.
- Trong cùng feature dùng đường dẫn tương đối, không import `index.ts` của chính nó.
- `index.ts` chỉ export những gì bên ngoài đang dùng, không `export *`.
- Đưa code vào `shared` khi đã có từ hai feature dùng và nó không chứa nghiệp vụ của riêng feature nào.

## 2. Công nghệ

| Việc | Dùng |
|---|---|
| Điều hướng, tải dữ liệu trang | React Router 8, chế độ data (`createBrowserRouter`) |
| Gọi API | axios, chỉ qua `shared/api/client.ts` |
| Component dựng sẵn | Ant Design 6: hộp thoại, nút, form, bảng, phân trang, thanh bên, ô chọn |
| Style | Tailwind CSS 4 là chính, SCSS Modules (`*.module.scss`) cho phần phức tạp, ghép class bằng `clsx` |
| Nền tảng (đề xuất) | React 19, TypeScript, Vite 8, oxlint, Vitest |
| Bản đồ | MapLibre GL JS 6, nền từ TileServer GL |

Không thêm tailwind-merge, styled-components, thư viện UI thứ hai, Redux, React Query hay `fetch` tự viết khi chưa hỏi.

## 3. Lệnh

```bash
npm install
npm run dev
npm run lint && npm run build && npx vitest run   # bắt buộc qua trước khi báo xong
```

`npm run build` đã gồm kiểm tra kiểu (`tsc -b`).

Cần Node từ 22.22 trở lên. Lần đầu chép `.env.example` thành `.env.local`. Bản đồ cần TileServer GL đang chạy; tắt nó thì trang vẫn dùng được, chỉ mất nền bản đồ. Vite không cho chạy hai lệnh `dev` hoặc hai lệnh `build` cùng lúc.

| Biến (`.env.local`) | Ý nghĩa |
|---|---|
| `DEV_API_TARGET` | địa chỉ BE khi dev, `http://127.0.0.1:8000`. Thiếu biến này thì phần trạm báo lỗi, phần còn lại vẫn chạy. Đổi xong phải chạy lại `npm run dev` |
| `DEV_API_TOKEN` | một token có trong `API_TOKENS` của BE. Không đặt tiền tố `VITE_`, vì biến `VITE_` bị đóng gói vào mã gửi cho trình duyệt |
| `VITE_MAP_STYLE` | URL `style.json` của TileServer GL |

BE chạy ở cổng 8000, TileServer GL ở cổng 8081.

## 4. Quy ước

### Style

**Chọn cách nào**

| Trường hợp | Dùng |
|---|---|
| Bố cục, khoảng cách, chữ, màu, hover, responsive | Tailwind |
| Animation nhiều bước, pseudo-element, selector theo phần tử con, ghi đè class của MapLibre | `<Tên>.module.scss` đặt cạnh component |
| Token, reset, font, style thẻ gốc | `app/global.css` |

Trên một phần tử, không để Tailwind và module cùng đặt một thuộc tính: module luôn thắng vì nằm ngoài `@layer`.

**Style global.** `app/global.css` là file global duy nhất, import một lần ở `main.tsx`. Phải là `.css`, không đổi sang `.scss`. Không thêm class riêng của component vào đây.

`@theme` là nơi duy nhất khai báo token: Tailwind dùng thành `bg-primary`, SCSS dùng `var(--color-primary)`. Bảng màu mặc định của Tailwind đã tắt (`--color-*: initial`). Không tạo thêm `_tokens.scss`. Giá trị lấy từ `docs/design-system.md` ở repo gốc, font Montserrat để sẵn trong `app/fonts/`.

| Token | Dùng cho |
|---|---|
| `primary` | chỉ tô mảng; chữ trắng trên màu này không đủ tương phản |
| `action`, `action-hover` | nút chính, link, mục đang chọn |
| `tint`, `tint-soft` | nền của mục đang chọn |
| `ink`, `ink-soft`, `body`, `muted` | chữ, từ đậm đến nhạt |
| `battery-low`, `battery-mid`, `battery-ok` | mức pin dưới 20%, 20 đến 40%, từ 40%. Ngưỡng nằm ở `features/vehicles/model/battery.ts` |
| `reserved` | chỗ đã giữ. Không dùng làm màu chữ |
| `route` | đường tìm được trên bản đồ. Xanh lục để không lẫn với `action` của ghim trạm |
| `heat-1` … `heat-5` | năm bậc nhu cầu |
| `map-*` | nền bản đồ, áp lúc chạy bằng `tintStyle`, không sửa `style.json` trên máy chủ |

**Ghép class.** Có điều kiện hoặc có từ hai nguồn class thì dùng `clsx`, không nối chuỗi. Component dùng chung nhận `className` và đặt cuối cùng, chỉ để bên ngoài chỉnh vị trí (margin, độ rộng); đổi màu hay cỡ thì thêm prop.

```tsx
import clsx from 'clsx'

const tone = {
  online: 'text-success',
  degraded: 'text-ink-soft',
  offline: 'text-inactive',
}
const label = { online: 'Hoạt động', degraded: 'Hoạt động một phần', offline: 'Ngừng hoạt động' }

type Props = { status: keyof typeof tone; compact?: boolean; className?: string }

export function StatusBadge({ status, compact = false, className }: Props) {
  return (
    <span className={clsx('inline-flex items-center font-medium', tone[status], compact ? 'text-xs' : 'text-sm', className)}>
      {label[status]}
    </span>
  )
}
```

- Viết đủ tên class. Tailwind không thấy class ghép kiểu `` `text-${color}` ``; dùng bảng tra như `tone` ở trên.
- Hạn chế giá trị tùy ý như `w-[37px]`; không dùng mã màu tùy ý như `bg-[#187173]`. Thiếu màu thì thêm vào `@theme`.
- Chuỗi class lặp lại thì tách component, không dùng `@apply`.
- Trong module: class viết camelCase, không lồng quá 2 cấp, dùng `var(--...)` cho màu và `calc(var(--spacing) * 2)` cho khoảng cách.

**Ant Design.** Component dựng sẵn lấy từ antd, màu và cỡ chữ khai trong `app/antdTheme.ts` rồi bọc một lần ở `main.tsx` bằng `ConfigProvider` (locale `vi_VN`) và `App`. antd không đọc được `var(--color-*)`, nên đổi token trong `global.css` thì phải sửa cả `antdTheme.ts`.

- `shared/ui/Modal`, `shared/ui/Button`, `shared/ui/Table` và `shared/ui/Toast` là lớp mỏng bọc antd, giữ API riêng của hệ (`size`, `tone`, `columns`). Component của feature dùng antd thẳng (`Form`, `Input`, `Select`, `TimePicker`, `Checkbox`).
- CSS của antd sinh lúc chạy nên nằm ngoài `@layer` và thắng class Tailwind cùng độ ưu tiên. Muốn Tailwind thắng thì thêm dấu `!`: `className="w-full!"`.
- Bảng: khai cột bằng `TableColumn` (`key`, `header`, `cell`, `sortBy`, `align`), backend đã cắt sẵn một trang nên `<Table>` tắt phân trang của antd và tự vẽ `Pagination` bên dưới. Tiêu đề cột sắp xếp được và từng số trang đều là link, vì trang và thứ tự nằm trên URL.
- Bảng tự cuộn: mỗi ô nằm trên một dòng, cột rộng bằng nội dung, phần thân bảng là khung cuộn duy nhất (cuộn cả ngang lẫn dọc, thanh cuộn ẩn, tiêu đề cột dính trên cùng). Muốn vậy thì trang phải cao bằng khung: `section` dùng `flex h-full min-h-0 flex-col`, khối bọc bảng dùng `flex min-h-0 flex-1 flex-col`.
- Số dòng mỗi trang: truyền `pageSizeLink` thì `<Table>` hiện ô chọn 10/20/50/100. Giá trị nằm trên URL (`page_size`), đọc bằng `readPageSize` trong `shared/lib/pageSize`; đổi số dòng thì về trang 1.
- Cột "Thao tác" của bảng dùng `shared/ui/RowAction`: nút chỉ có icon, tên việc nằm ở `aria-label` và tooltip (`Sửa trạm`, `Mở trạm`, `Xóa trạm`). Đừng thêm chữ vào nút, cột sẽ chật.
- Thông báo ngắn: `useToast()` trong `shared/ui/Toast` bọc `message` của antd lấy từ `App.useApp()`. Gọi `toast('Đã lưu')` cho việc xong, `toast('Không lưu được', 'error')` cho lỗi. Phải nằm trong `<App>` của antd, đã bọc sẵn ở `main.tsx`.
- Thanh bên dùng `Menu` của antd: mỗi mục là một `Link` nằm trong `label`, nên vẫn có `aria-current` và mở được bằng chuột giữa.
- Thanh bên thu gọn: `Menu` của antd có độ rộng riêng (`collapsedWidth`, mặc định 90px). Nó phải khớp với độ rộng thanh bên trừ padding của khung cuộn, nếu không menu tràn ra ngoài và icon lệch khỏi giữa.

**Thanh bên và icon.** `Sidebar` nhận mảng `items` rồi đổi sang `items` của antd `Menu`: link (`to`), menu con (`children`), nhóm (`type: 'group'`), vạch chia (`type: 'divider'`), kèm `badge` và `disabled`. Logo đầy đủ và thu nhỏ nằm trong `app/assets/`. Nút thu gọn nằm cạnh logo (`onCollapse`); logo là link về trang `brand.to`, khi thu gọn thì thành nút mở rộng, tài khoản nằm ở chân thanh (`account`). Thêm màn hình mới: thêm route trong `router.tsx`, thêm object trong `navItems.ts` và xóa key khỏi `plannedScreens`. Thêm icon: thêm `<symbol>` vào `shared/ui/Icon/icons.svg` và tên vào `names.ts`. Logo, phần lớn icon và ảnh xe là của Green SM, cần xin phép trước khi dùng chính thức.

**Không inline style**, kể cả `element.style`, biến CSS truyền qua `style`, hay thẻ `<style>`. Khi giá trị thay đổi theo dữ liệu:

- Tập giá trị hữu hạn (trạng thái, 5 bậc màu nhiệt): mỗi giá trị một class.
- Thanh tỉ lệ, mức pin: `<meter>`, `<progress>`, hoặc thuộc tính SVG như `<rect width={...}>`.
- Màu cho lớp MapLibre: đọc token bằng `getComputedStyle(document.documentElement).getPropertyValue('--color-primary').trim()`, vì MapLibre không hiểu `var(...)`.

### Router

- Import từ `react-router`; riêng `RouterProvider` lấy từ `react-router/dom`. Không cài `react-router-dom`.
- Khai báo mọi route trong `app/router.tsx`, có `errorElement`. Tải trang bằng `lazy: () => import('@/features/proposals')`; `index.ts` của feature export `Component` và `loader`. Feature có nhiều trang thì dùng `lazy` dạng object để chọn từng export.
- Dữ liệu đầu trang lấy trong `loader`, truyền `request.signal` cho axios. Không gọi API lần đầu bằng `useEffect`.
- Dữ liệu từ API thật: loader trả thẳng promise `toResult(...)`, không `await`, component đọc bằng `useResult`. Trang hiện ngay, API lỗi thì chỉ khung liên quan hiện `LoadError` chứ không mất cả trang.
- Bộ lọc, tab, mục đang chọn để trên URL (`useSearchParams`), để gửi link được.
- Ba trang quản lý trạm dùng chung một route `stations/:category` và một component; nhóm lấy từ `adminGroups`. `navKeyOf` phải lấy cả đoạn thứ hai của đường dẫn thì mục đang chọn ở thanh bên mới đúng.
- Trang con cần tài khoản đang dùng thì đọc `useRouteLoaderData<LayoutData>('root')`, không gọi lại `getAccount`.

### API

- Chỉ gọi qua `shared/api/client.ts` (`baseURL: '/api/v1'`, có `timeout`). Component không import axios; mỗi feature có thư mục `api/` với hàm đặt theo `operationId` của hợp đồng, ví dụ `listProposals`.
- Hợp đồng là `contracts/openapi.yaml` ở repo BE. Kiểu dữ liệu giữ nguyên snake_case, không tự đoán trường.
- Interceptor đổi lỗi axios thành `ApiError { status, code, requestId }`, trừ request đã hủy. Dạng lỗi của BE: `{"error":{"code","message","request_id"}}`.
- Rẽ nhánh theo `code`, không theo `message`. Mã chưa biết thì hiện câu chung kèm `request_id`.
- `POST /reservations` cần header `Idempotency-Key` (UUID): tạo một lần cho mỗi lần người dùng bấm, thử lại thì dùng lại khóa đó.
- Danh sách nhận `page`, `page_size`, `search`, `sort_by`, `sort_dir` và trả `{"items", "page", "page_size", "total"}`. Riêng bảng tăng liên tục (sự kiện, log, lịch sử) dùng `cursor` / `next_cursor`, không có tổng số.
- Thêm, sửa, xóa chỉ trả `{"id"}`. Cần dữ liệu mới thì gọi lại API danh sách hoặc chi tiết. Dòng trong danh sách ít trường hơn chi tiết, là hai kiểu riêng.
- Thêm trạm phải khai luôn trụ sạc (loại xe, công suất, số cổng) hoặc tủ pin (số ngăn, loại pin). Thiếu thì BE trả 400 `STATION_EQUIPMENT_INVALID`, và trạm không có trụ sẽ không khớp bộ lọc nhóm nên biến mất khỏi chính trang vừa thêm.
- Xóa trạm là xóa mềm, phải gửi `deleted_by`. Chưa có đăng nhập nên lấy tên tài khoản ở thanh bên.

### Hiển thị

- API trả giờ UTC; hiện theo `Asia/Ho_Chi_Minh`, 24 giờ, `22/12/2026`. Số dùng `Intl.NumberFormat('vi-VN')`.
- API trả mét, giây, VND; `_pct` từ 0 đến 100, còn `_ratio` từ 0 đến 1.
- Không hiện mã kỹ thuật như `low_soc`. Viết "Mức pin", không viết "SoC".
- Trạng thái luôn có chữ hoặc biểu tượng đi kèm màu. Bấm được thì dùng `<button>` hoặc `<a>`, có viền focus.
- Tên trong code tiếng Anh, comment tiếng Việt.

## 5. Ranh giới

**Luôn làm:** xử lý đủ bốn trạng thái đang tải, trống, lỗi, có dữ liệu; viết test cho hàm định dạng, đổi lỗi và luật hiển thị.

**Hỏi trước:** thêm dependency; đổi token hoặc cấu trúc thư mục; cần trường hoặc API chưa có trong hợp đồng.

**Không bao giờ:** inline style; tắt luật lint hay xóa test để qua kiểm tra; để token hoặc mật khẩu trong code hay biến `VITE_`; commit `.env.local`; làm nút duyệt hàng loạt hoặc tự động duyệt đề xuất.

## 6. Dễ sai

**BE hiện tại**
- Mới có endpoint của trạm, kịch bản, phường và danh mục. Kiểu dữ liệu của các feature khác trong `features/*/model/types.ts` là tạm. Có hợp đồng thì sửa kiểu theo hợp đồng, đổi hàm trong `features/*/api` sang gọi API.
- Số đang sạc và còn trống của trạm là số mô phỏng, đổi mỗi 10 phút. Nơi nào hiện số này phải có `SimulatedNote` hoặc ghi "Số mô phỏng".
- Trạm trên bản đồ là ô vector (`/stations/tiles`), BE gom cụm sẵn. Không tải hết trạm về trình duyệt.
- Cụm trạm chỉ mang `count` và `same_place`, không mang số chỗ trống, nên lọc "còn chỗ / hết chỗ" không áp được cho cụm: đang lọc thì ẩn cụm, phóng to mới thấy từng trạm. Muốn lọc cả cụm thì BE phải nhận tham số trong `/stations/tiles`.
- Bản đồ lọc pin theo ba mức 30/60 (`features/map/model/mapFilters.ts`), còn màu ghim vẫn theo ngưỡng 20/40 của hệ thiết kế. Hai chỗ này cố ý khác nhau nên nhãn cũng khác: "Lọc theo mức pin" và "Màu pin trên bản đồ".
- Quyết định duyệt, từ chối hiện chỉ lưu trong bộ nhớ, tải lại trang là mất.
- BE không bật CORS, nên phải đi qua proxy của Vite.
- Chưa có API đăng nhập hay lấy vai trò; cách đăng nhập thật chưa chốt. `DEV_API_TOKEN` chỉ dùng khi dev.

**Nghiệp vụ**
- Đề xuất đổi trạng thái khi đang xem. Duyệt gặp 409 `PROPOSAL_STALE` hoặc `PROPOSAL_NOT_PENDING` thì báo lý do và tải lại, không gửi lại.
- Duyệt `reserve`, `redirect`, `battery_transfer` là thực thi ngay, nên nút phải nói rõ việc sẽ làm. `planning` và `scenario` chỉ ghi nhận quyết định.
- Từ chối bắt buộc có lý do. `source: "template"` thì ghi "Lý do soạn theo mẫu".
- `expires_at` có thể đã qua mà `status` vẫn là `pending`: tự so với giờ hiện tại rồi khóa nút duyệt.

**Kỹ thuật**
- `main` là vùng cuộn và phải có `relative`. Bỏ đi thì phần tử `sr-only` kéo dài cả trang, sinh ra thanh cuộn thứ hai.
- CSS của MapLibre đặt `position: relative` cho khung bản đồ. Muốn định vị thì bọc thêm một `div` bên ngoài.
- Đường nối trong đề xuất là đường thẳng, vì chưa nối GraphHopper.
- Không cập nhật định kỳ bằng `useRevalidator`: loader lỗi một lần là `errorElement` thay cả trang. Dùng `useResult` trong `shared/lib`: giữ dữ liệu cũ khi lỗi và cho biết giờ của số đang hiện.
- Tailwind 4 không hỗ trợ chính thức Sass và khuyên hạn chế dùng cùng CSS Modules. Hai bên chạy được cùng nhau ở đây vì `global.css` là CSS thường và module chỉ đọc biến CSS. Không dùng `@apply`, `@reference`, `theme()` trong `.module.scss`: build không báo lỗi nhưng style không có tác dụng.
- Tailwind 4 cần Chrome 111, Safari 16.4, Firefox 128 trở lên.
- Gõ sai tên class trong CSS Modules không báo lỗi, chỉ ra `undefined`.
- Vite 8 dùng Sass 1.x. Không ép lên Sass 2.
- MapLibre 6 với Vite cần `setWorkerUrl(workerUrl)`, với `workerUrl` import từ `maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url`.
- Tọa độ MapLibre và GeoJSON là `[lng, lat]`, còn API trả `{lat, lng}`.
- Tạo map trong `useEffect` và gọi `map.remove()` khi dọn dẹp. Khung chứa phải có chiều cao, đặt bằng Tailwind hoặc SCSS.
- Giữ dòng ghi nguồn © OpenStreetMap trên bản đồ.
