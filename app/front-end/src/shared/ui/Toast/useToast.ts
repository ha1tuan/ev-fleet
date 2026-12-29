import { App } from 'antd'
import { useCallback } from 'react'

/** Báo xong việc hay báo lỗi. Lỗi có icon và màu riêng của antd. */
export type ToastTone = 'success' | 'error'

/** Giữ nguyên 4 giây như bản cũ: đủ lâu để đọc hết một câu tiếng Việt. */
const VISIBLE_S = 4

/**
 * Thông báo ngắn ở đỉnh màn hình, dùng `message` của antd.
 * Phải nằm trong `<App>` của antd (bọc một lần ở `main.tsx`), nếu không message mất theme.
 */
export function useToast() {
  const { message } = App.useApp()
  return useCallback(
    (text: string, tone: ToastTone = 'success') => {
      // `key` theo nội dung: bấm nhiều lần cùng một việc thì chỉ một thông báo, tính giờ lại từ đầu.
      message.open({ type: tone, content: text, duration: VISIBLE_S, key: text })
    },
    [message],
  )
}
