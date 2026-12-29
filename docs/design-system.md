# Green SM – Design System (trích xuất từ website)
 
- **Nguồn:** https://www.greensm.com/vn-vi/news/tinh-nang-multi-service-tren-ung-dung-xanh-sm
- **Ngày trích xuất:** 24/12/2026, bằng Chrome DevTools MCP
- **Viewport đã đo:** 1440×900, 820×1180, 390×844
- **Nền tảng nhận diện được:** Next.js, Tailwind CSS, Radix UI, token kiểu shadcn/ui, nội dung bài viết từ WordPress
 
**Cách đọc tài liệu.** Đây là bản dựng lại từ CSS đang chạy, không phải tài liệu chính thức của Green SM.
 
- **[Trang]**: đo trực tiếp trên trang bài viết này.
- **[CSS]**: có khai báo trong stylesheet dùng chung, nhưng không thấy xuất hiện trên trang này.
- Mục nào là đề xuất hoặc suy luận sẽ được ghi rõ.
 
---
 
## 1. Tổng quan phong cách
 
- Nền trắng, chữ xám đậm, một màu nhấn chính là xanh ngọc `#28BDBF`. Vàng `#FFCA00` chỉ thấy ở logo.
- Một họ chữ duy nhất là Montserrat; phân cấp bằng cỡ chữ và độ đậm.
- Phân tách khối bằng đường viền mảnh và nền xám rất nhạt. Bóng đổ chỉ dùng cho lớp nổi (mega menu, thanh cookie).
- Bo góc mềm: nút 8px, ảnh card 16px, tab 24px, nút icon tròn hoàn toàn.
 
---
 
## 2. Màu sắc
 
### 2.1. Thương hiệu
 
| Token | Giá trị | Vai trò | Nguồn |
|---|---|---|---|
| `--primary` | `#28BDBF` | Nền nút chính, tab đang chọn, link "Xem thêm" | [Trang] |
| `--primary-foreground` | `#28BCBFB1` (~69% alpha) | Nền nút chính khi hover | [Trang] |
| `--semantic-text-sub-headline-brand` | `#28BDBF` | Mục hiện tại của breadcrumb | [Trang] |
| `--semantic-brand-50` | `#E3F8F8` | Nền nhạt | [CSS] |
| `--semantic-brand-200` | `#BCE8E8` | Viền, vòng sáng 3px | [CSS] |
| `--semantic-brand-600` | `#22B1B3` | Nền đậm hơn primary | [CSS] |
| `--semantic-brand-700` | `#209799` | Trùng giá trị với `link01` | [CSS] |
| `--semantic-brand-800` | `#3C7475` | Chữ/nền khi hover | [CSS] |
| `--accent` | `#D4F2F2` | Nền tint | [CSS] |
| `--accent-foreground` | `#187173` | Chữ trên nền tint; màu focus ring | [CSS] |
| `--semantic-brand-secondary-600` | `#E3BB42` | Vàng phụ | [CSS] |
 
**Màu logo [Trang]:** xanh `#2DCCD3`, vàng `#FFCA00`. Xanh của logo khác với xanh của giao diện (`#28BDBF`).
 
> Lưu ý tên gọi: `--primary-foreground` ở đây là màu **nền hover**, không phải màu chữ trên nền primary như quy ước shadcn/ui. Chữ trên nút chính dùng `#FFFFFF`.
 
### 2.2. Chữ
 
| Token | Giá trị | Vai trò | Nguồn |
|---|---|---|---|
| `--semantic-text-heading-primary` | `#111827` | H1, tiêu đề card, link footer | [Trang] |
| `--semantic-text-heading-secondary` | `#374151` | Badge | [Trang] |
| `--semantic-fg-button-link02` | `#374151` | Link trên thanh điều hướng | [Trang] |
| `--semantic-fg-button-link01` | `#209799` | Link hover, link phụ trong mega menu | [Trang] |
| `--semantic-text-body` | `#4B5563` | Ngày đăng, mô tả card, breadcrumb | [Trang] |
| `--semantic-text-placeholder` | `#6B7280` | Tiêu đề cột footer, tab chưa chọn | [Trang] |
| `--c-fg-main` | `#333333` | Trùng giá trị màu chữ mặc định và thân bài | [Trang] |
| *(không có token)* | `#0EA5E9` | Link trong thanh cookie | [Trang] |
| *(không có token)* | `#D1D5DB` | Chữ nút "Từ chối" | [Trang] |
| `--c-fg-sub` | `#7F7F7F` | Chữ phụ | [CSS] |
| `--c-fg-disable` | `#B3B3B3` | Chữ bị vô hiệu | [CSS] |
 
### 2.3. Nền và viền
 
| Token | Giá trị | Vai trò | Nguồn |
|---|---|---|---|
| `--background` | `#FFFFFF` | Nền trang, thanh điều hướng | [Trang] |
| `--semantic-background-bg-secondary` | `#F9FAFB` | Nền footer, badge, cột phải mega menu | [Trang] |
| `--semantic-border-border-tertiary` | `#F3F4F6` | Nền dải bản quyền | [Trang] |
| `--semantic-border-secondary` | `#E5E7EB` | Viền mặc định, đường phân cách | [Trang] |
| `--semantic-border-primary` | `#D1D5DB` | Viền ô chọn, tab chưa chọn | [Trang] |
| `--c-bg-element-disable` | `#E6E6E6` | Nền nút bị vô hiệu | [CSS] |
 
**Gradient [Trang]:** thẻ tải ứng dụng trong mega menu
 
```css
background: linear-gradient(#D5FEFF, #F0FCD5 95%);
```
 
### 2.4. Trạng thái [CSS]
 
| Trạng thái | Nền (50) | Viền (200) | Chữ (700) | Khác |
|---|---|---|---|---|
| Thành công | `#F0FDF4` | `#BBF7D0` | `#15803D` | 500: `#22C55E` |
| Cảnh báo | `#FFFBEB` | `#FDE68A` | `#B45309` | – |
| Lỗi | `#FEF2F2` | `#FECACA` | `#B91C1C` | chữ lỗi: `#DC2626`; `--destructive`: `#E60A32` |
| Thông tin | `#F0F9FF` | `#BAE6FD` | `#0369A1` | – |
 
Stylesheet còn một bộ token thứ hai tiền tố `--c-status-*` với giá trị khác (ví dụ lỗi `#E60A32` trên `#FFE1E1`).
 
---
 
## 3. Typography
 
**Font:** `Montserrat` (variable, 100–900), dự phòng `Montserrat Fallback`. Letter-spacing mặc định ở mọi cấp.
 
### 3.1. Thang chữ [Trang]
 
| Vai trò | Desktop (cỡ/dòng) | Mobile (cỡ/dòng) | Độ đậm | Màu |
|---|---|---|---|---|
| H1 bài viết | 32/40 | 26/40 | 700 | `#111827` |
| H2 trong bài | 26/34 | 24/34 | 700 | `#333333` |
| Tiêu đề khu vực | 24/32 | 24/32 | 700 | `#111827` |
| H3 trong bài | 22/34 | 20/34 | 700 | `#333333` |
| Tiêu đề card | 18/28 | 16/24 | 600 (mobile 700) | `#111827` |
| Đoạn văn, danh sách | 16/28 | 16/28 | 400 | `#333333` |
| Mô tả card | 16/24 | 14/20 | 400 | `#4B5563` |
| Link điều hướng | 16/24 | menu mobile 16/24, đậm 700 | 600 | `#374151` |
| Nút lớn | 16/24 | 14/20 | 500 | `#FFFFFF` |
| Nút nhỏ (header) | 14/20 | 14/20 | 500 | `#FFFFFF` |
| Link footer | 14/20 | – | 600 | `#111827` |
| Meta, breadcrumb | 14/20 | 14/20 | 400 | `#4B5563` |
| Tiêu đề cột footer | 12/18, in hoa | – | 700 | `#6B7280` |
 
**Các cấp còn lại trong nội dung bài [CSS]:** H4 20px (mobile 18px), H5 và H6 18px, đều 700 và line-height 34px. `figcaption` 0.75em, căn giữa.
 
---
 
## 4. Khoảng cách
 
Theo thang 4px của Tailwind.
 
| Giá trị | Nơi dùng [Trang] |
|---|---|
| 8px | Icon với chữ, tiêu đề card với mô tả |
| 10px | Giữa các link footer, sau đoạn văn |
| 12px | Ngày với badge, ngày với H1 |
| 16px | Lề ngang mobile, padding dọc header |
| 24px | Dưới H1, padding dọc breadcrumb |
| 32px | Lề ngang tablet, giữa link điều hướng, ảnh với nội dung card, giữa các card |
| 40px | Logo với menu, thụt đầu danh sách, padding dọc khu nội dung mobile |
| 48px | Padding dọc khu nội dung tablet |
| 64px | Khoảng cách hai cột, padding dọc khu nội dung desktop |
| 80px | Padding trên của footer desktop |
 
---
 
## 5. Bố cục và responsive
 
### 5.1. Breakpoint
 
| Tiền tố | Min-width |
|---|---|
| `xs` | 320px |
| `sm` | 480px |
| `md` | 794px |
| `lg` | 1240px |
| `xl` | 1440px |
 
Các mốc này **khác mặc định của Tailwind**. CSS còn media query ở 1652px và 1921px cho `.container`; không xác định được tên tiền tố.
 
### 5.2. Container
 
- Rộng tối đa **1216px**, căn giữa.
- Lề ngang: 16px → 32px (`md`) → 0 (`lg`).
 
### 5.3. Trang bài viết [Trang]
 
| Vùng | Desktop (≥1240px) | Dưới 1240px |
|---|---|---|
| Header | Cố định, cao ~69px, menu đầy đủ | Logo, nút gọi, nút hamburger |
| Nội dung | Lưới 3 cột, bài chiếm 2 cột (~789px) | 1 cột |
| Bài gần đây | Cột thứ 3 (~363px) | Nằm dưới bài viết |
| Footer | Thông tin công ty 3/12, 5 cột link 9/12 | Ẩn các cột link |
 
Nội dung cuộn bên trong `#scroll-layout` (cao `100dvh - 68px`), không phải trên `body`.
 
---
 
## 6. Bo góc, viền, bóng, lớp
 
### Bo góc
 
| Giá trị | Nơi dùng |
|---|---|
| 4px | Ảnh QR ở banner |
| 8px | Nút, ô chọn |
| 10px | Card tuyển dụng trong mega menu |
| 16px | Ảnh card, thẻ tải ứng dụng |
| 20px | Badge |
| 24px | Tab |
| 9999px | Nút chia sẻ |
 
### Viền
 
Khai báo 1px, kiểu solid, màu `#E5E7EB` hoặc `#D1D5DB`.
 
### Bóng
 
| Tên | Giá trị | Nguồn |
|---|---|---|
| `shadow-xs` | `0 1px 2px rgba(18,26,43,.05)` | [CSS] |
| `shadow-sm` | `0 1px 2px rgba(18,26,43,.10), 0 1px 2px -1px rgba(18,26,43,.06)` | [Trang] tab đang chọn |
| `shadow-md` | `0 4px 6px -2px rgba(18,26,43,.10), 0 2px 4px -2px rgba(18,26,43,.06)` | [CSS] |
| `shadow-xl` | `0 20px 25px -4px rgba(18,26,43,.10), 0 8px 8px -6px rgba(18,26,43,.04)` | [Trang] mega menu |
| `light-shadow-08` | `0 4px 8px rgba(0,0,0,.14), 0 0 2px rgba(0,0,0,.12)` | [Trang] thanh cookie |
| `light-Shadow-mid-high` | `0 8px 16px rgba(0,0,0,.14), 0 0 2px rgba(0,0,0,.12)` | [CSS] |
| `light-shadow-64` | `0 32px 64px rgba(0,0,0,.24), 0 0 8px rgba(0,0,0,.20)` | [CSS] |
 
### Z-index
 
Header và thanh cookie `50`, mega menu `450`, menu mobile `99999`.
 
---
 
## 7. Chuyển động
 
| Thành phần | Thời lượng | Easing |
|---|---|---|
| Đổi màu nút, link | 150ms | `cubic-bezier(.4,0,.2,1)` |
| Link điều hướng | 300ms | `ease` |
| Xoay mũi tên accordion (180°) | 200ms | `cubic-bezier(.4,0,.2,1)` |
| Mở/đóng accordion | 200ms | `ease-out` |
| Banner tải ứng dụng (opacity, transform) | 300ms | `ease-out` |
 
Hiệu ứng hover chỉ bật khi `(hover: hover) and (pointer: fine)`.
 
---
 
## 8. Component
 
### 8.1. Nút
 
| Thuộc tính | Chính – nhỏ | Chính – lớn | Phụ ("Từ chối") |
|---|---|---|---|
| Cao | 36px | 48px (mobile 40px) | 48px (mobile 40px) |
| Padding ngang | 8px | 12px | 12px |
| Chữ | 14/20, 500 | 16/24, 500 | 16/24, 600 |
| Màu chữ | `#FFFFFF` | `#FFFFFF` | `#D1D5DB` |
| Nền | `#28BDBF` | `#28BDBF` | `#FFFFFF` |
| Bo góc | 8px | 8px | 8px |
 
| Trạng thái | Kiểu |
|---|---|
| Hover | Nền `#28BCBFB1` |
| Focus-visible | Ring 2px `#187173` |
| Disabled | Nền `#E6E6E6`, chữ `#B3B3B3`, `cursor: not-allowed` |
 
Hover đã được kiểm tra trên trang; focus và disabled lấy từ class CSS. Icon trong nút 20px, cách chữ 8px.
 
### 8.2. Header
 
- Cố định trên cùng, nền trắng, viền dưới `#E5E7EB`, padding dọc 16px. Logo 110×32px.
- Link: 16px/600, `#374151` → hover `#209799`; cách nhau 32px.
- Mục có menu con kèm mũi tên 20px, cách chữ 8px.
 
### 8.3. Mega menu
 
- Rộng toàn màn hình, nằm ngay dưới header, `shadow-xl`.
- **Bên trái:** hàng tab và lưới dịch vụ 2 cột. Mỗi dòng cao 64px, padding 12px 8px, ảnh cao 40px, chữ 16px/600.
- **Bên phải (484px, nền `#F9FAFB`):** thẻ tải ứng dụng có QR 160px và card tuyển dụng.
- **Dải dưới:** cao 64px, link kèm icon 20px màu `#209799`, hover gạch chân.
 
### 8.4. Tab dạng viên thuốc
 
- Cao ~42px, padding 8px 14px, bo 24px, chữ 16px/600, cách nhau 8px.
- Chưa chọn: nền trong suốt, viền `#D1D5DB`, chữ `#6B7280`.
- Đang chọn: nền và viền `#28BDBF`, chữ trắng, `shadow-sm`.
 
### 8.5. Breadcrumb
 
Icon nhà 16px, dấu `/` 20px, khoảng cách 8px, chữ 14/20. Mục thường `#4B5563`, mục hiện tại `#28BDBF`.
 
### 8.6. Card tin tức
 
```
[ Ảnh – bo 16px, object-fit: cover, cao tối thiểu 214px (mobile 200px) ]
            32px
Ngày 14/20 #4B5563  –12px–  [Badge "Mới"]
            12px
Tiêu đề 18/28 600, tối đa 2 dòng
            8px
Mô tả 16/24 #4B5563, tối đa 2 dòng
```
 
Card không có nền, viền hay bóng. Cả card là một link.
 
### 8.7. Badge
 
Cao 24px, padding ngang 10px, bo 20px, nền `#F9FAFB`, viền `#E5E7EB`, chữ 14/20, 600, `#374151`.
 
### 8.8. Nút chia sẻ
 
Hình tròn 40px, viền `#E5E7EB`, icon 20px, cách nhau 16px, căn phải dưới đường phân cách cuối bài.
 
### 8.9. Ô chọn khu vực
 
Cao 48px, padding 8px 16px, bo 8px, nền trắng, viền `#D1D5DB`, chữ 14/20. Hover viền `#28BCBFB1`, focus viền `#28BDBF`.
 
### 8.10. Accordion (menu mobile)
 
Tiêu đề 16px/700, padding dọc 12px, mũi tên 24px xoay 180° khi mở. Dòng con cao 64px, ảnh cao 40px.
 
### 8.11. Banner tải ứng dụng
 
Cao 64px, xuất hiện ngay dưới header sau khi cuộn trang. Chữ 16px/700, QR 40px, hai nút kho ứng dụng 135×41px, nền là ảnh họa tiết lá.
 
### 8.12. Thanh cookie
 
Cố định ở đáy, nền trắng, bóng `light-shadow-08`, padding dọc 24px (mobile 12px). Desktop một hàng; mobile chữ ở trên, hai nút chia 1/3 và 2/3.
 
### 8.13. Footer
 
- Nền `#F9FAFB`; dải bản quyền cuối `#F3F4F6`.
- Link hover `#209799`. Mục "Sắp ra mắt": `#6B7280`, opacity 60%, `not-allowed`.
- Icon mạng xã hội 24px, cách nhau 16px.
 
### 8.14. Nội dung bài viết
 
| Phần tử | Kiểu | Nguồn |
|---|---|---|
| Đoạn, danh sách, ảnh | Cách dưới 10px | [Trang] |
| Tiêu đề H2, H3 | Không có margin riêng | [Trang] |
| `ul` | Dấu chấm tròn, thụt 40px | [Trang] |
| Ảnh | Rộng hết cột, không bo góc | [Trang] |
| Link | `#28BDBF` | [CSS] |
| `blockquote` | Viền trái 5px `#28BDBF`, padding 10px 20px | [CSS] |
 
---
 
## 9. Icon và hình ảnh
 
- Icon giao diện dạng nét, chủ yếu 20px; 16px ở breadcrumb, 24px ở menu mobile.
- Dịch vụ dùng hình minh họa 3D nền trong suốt, tông xanh ngọc và xám.
- Ảnh tin tức hiển thị theo tỷ lệ khoảng 16:9.
 
---
 
## 10. Độ tương phản
 
Ngưỡng WCAG AA: 4.5:1 cho chữ thường, 3:1 cho chữ lớn (từ 24px, hoặc từ 18.66px đậm).
 
| Cặp màu | Tỷ lệ | Chữ thường |
|---|---|---|
| `#111827` trên trắng | 17.74 | Đạt |
| `#333333` trên trắng | 12.63 | Đạt |
| `#374151` trên trắng | 10.31 | Đạt |
| `#4B5563` trên trắng | 7.56 | Đạt |
| `#6B7280` trên `#F9FAFB` | 4.63 | Đạt |
| `#187173` trên `#D4F2F2` | 4.87 | Đạt |
| `#209799` trên trắng | 3.53 | **Không đạt** |
| `#0EA5E9` trên trắng | 2.77 | **Không đạt** |
| Trắng trên `#28BDBF` (nút chính) | 2.30 | **Không đạt** |
| Trắng trên nút chính khi hover | 1.80 | **Không đạt** |
| `#D1D5DB` trên trắng ("Từ chối") | 1.47 | **Không đạt** |
 
**Đề xuất nếu tái sử dụng (không có trên site gốc):** dùng `#187173` (5.76:1 với trắng) cho nền nút có chữ trắng và cho link; giữ `#28BDBF` cho mảng trang trí.
 
---
 
## 11. Điểm chưa nhất quán
 
1. Nhiều sắc xanh gần nhau cùng tồn tại: `#28BDBF`, `#2DCCD3`, `#22B1B3`, `#20C5BA`, `#14ABB2`, `#05A0A9`, `#00A7B5`.
2. Ba lớp token chồng nhau: shadcn (`--primary`), `--semantic-*` và `--c-*`.
3. Nhiều màu viết cứng trong class thay vì dùng token, ví dụ `text-[#0EA5E9]`.
4. H1 dùng `#111827` còn H2, H3 trong bài dùng `#333333`.
5. Hover làm nút chính **nhạt đi**, khiến chữ trắng khó đọc hơn.
 
---
 
## 12. Token dùng lại
 
**Web điều hành dùng token này ở hai nơi.** `app/front-end/src/app/global.css` khai trong `@theme` cho Tailwind và SCSS; `app/front-end/src/app/antdTheme.ts` chép lại cho Ant Design, vì antd không đọc được `var(--color-*)`. Đổi giá trị thì sửa cả hai file.
 
### CSS
 
Tên biến dưới đây được đặt lại cho gọn; giá trị lấy từ site.
 
```css
:root {
  /* Thương hiệu */
  --color-primary: #28bdbf;
  --color-primary-hover: #28bcbfb1;
  --color-brand-50: #e3f8f8;
  --color-brand-200: #bce8e8;
  --color-brand-600: #22b1b3;
  --color-brand-700: #209799;
  --color-brand-800: #3c7475;
  --color-accent: #d4f2f2;
  --color-accent-fg: #187173;
  --color-logo-teal: #2dccd3;
  --color-logo-yellow: #ffca00;
 
  /* Chữ */
  --color-heading: #111827;
  --color-heading-2: #374151;
  --color-content: #333333;
  --color-body: #4b5563;
  --color-placeholder: #6b7280;
  --color-link: #209799;
 
  /* Nền, viền */
  --color-bg: #ffffff;
  --color-bg-secondary: #f9fafb;
  --color-bg-tertiary: #f3f4f6;
  --color-border: #e5e7eb;
  --color-border-strong: #d1d5db;
 
  /* Trạng thái */
  --color-success: #15803d;
  --color-success-bg: #f0fdf4;
  --color-warning: #b45309;
  --color-warning-bg: #fffbeb;
  --color-error: #b91c1c;
  --color-error-bg: #fef2f2;
  --color-info: #0369a1;
  --color-info-bg: #f0f9ff;
 
  /* Chữ và hình khối */
  --font-sans: "Montserrat", sans-serif;
  --radius-button: 8px;
  --radius-card: 16px;
  --radius-badge: 20px;
  --radius-tab: 24px;
  --radius-full: 9999px;
 
  /* Bóng */
  --shadow-sm: 0 1px 2px rgba(18, 26, 43, .10), 0 1px 2px -1px rgba(18, 26, 43, .06);
  --shadow-xl: 0 20px 25px -4px rgba(18, 26, 43, .10), 0 8px 8px -6px rgba(18, 26, 43, .04);
  --shadow-bar: 0 4px 8px rgba(0, 0, 0, .14), 0 0 2px rgba(0, 0, 0, .12);
 
  /* Bố cục, chuyển động */
  --container: 1216px;
  --header-height: 68px;
  --ease: cubic-bezier(.4, 0, .2, 1);
  --duration-fast: 150ms;
  --duration-base: 300ms;
}
```
 
### Tailwind (v3)
 
```js
module.exports = {
  theme: {
    screens: { xs: '320px', sm: '480px', md: '794px', lg: '1240px', xl: '1440px' },
    extend: {
      fontFamily: { sans: ['Montserrat', 'sans-serif'] },
      maxWidth: { container: '1216px' },
      colors: {
        primary: { DEFAULT: '#28BDBF', hover: '#28BCBFB1' },
        brand: { 50: '#E3F8F8', 200: '#BCE8E8', 600: '#22B1B3', 700: '#209799', 800: '#3C7475' },
        accent: { DEFAULT: '#D4F2F2', foreground: '#187173' },
        heading: { DEFAULT: '#111827', secondary: '#374151' },
        content: '#333333',
        body: '#4B5563',
        placeholder: '#6B7280',
        surface: { DEFAULT: '#FFFFFF', secondary: '#F9FAFB', tertiary: '#F3F4F6' },
        line: { DEFAULT: '#E5E7EB', strong: '#D1D5DB' },
      },
    },
  },
};
```
 
---
 
## 13. Giới hạn
 
- Chỉ khảo sát **một trang bài viết**. Form, modal, bảng, trang chủ và luồng đặt xe chưa được đo.
- Token [CSS] có thể là mã cũ không còn dùng.
- Logo, hình ảnh và nhận diện thương hiệu thuộc về Green SM; hãy xin phép trước khi dùng lại.