/**
 * Bề ngang hộp thoại, tính bằng px. Mặc định `xl` vì form trong hệ này đều hai cột; hẹp hơn
 * thì nhãn xuống dòng và ô nhập của hai cột lệch nhau. Hộp thoại chỉ hỏi lại một câu dùng `sm`.
 */
export type ModalSize = 'sm' | 'md' | 'lg' | 'xl'

export const MODAL_WIDTH: Record<ModalSize, number> = {
  sm: 448,
  md: 576,
  lg: 768,
  xl: 1024,
}
