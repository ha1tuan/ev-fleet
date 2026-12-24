import type { SidebarAccountInfo } from './types'
import { initials } from './initials'
import styles from './Sidebar.module.scss'

type Props = { account: SidebarAccountInfo; collapsed: boolean }

export function SidebarAccount({ account, collapsed }: Props) {
  // Khi thu gọn, tên chỉ hiện lúc rê chuột nên ảnh đại diện phải mang tên cho trình đọc màn hình.
  const avatarA11y = collapsed ? { role: 'img', 'aria-label': account.name } : { 'aria-hidden': true }
  return (
    <div className={styles.account}>
      <span className={styles.avatar} {...avatarA11y}>
        {initials(account.name)}
      </span>
      <span className={styles.label}>
        <strong>{account.name}</strong>
        {account.detail && <small>{account.detail}</small>}
      </span>
    </div>
  )
}
