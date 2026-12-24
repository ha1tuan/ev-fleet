import clsx from 'clsx'
import { useEffect, useMemo, useState } from 'react'
import { Outlet, useLoaderData, useLocation, useNavigation } from 'react-router'
import { openProposals, useExpiryClock } from '@/features/proposals'
import { Icon } from '@/shared/ui/Icon'
import { Sidebar } from '@/shared/ui/Sidebar'
import { ToastProvider } from '@/shared/ui/Toast'
import logoCompact from './assets/logo-compact.png'
import logoFull from './assets/logo-full.svg'
import type { layoutLoader } from './layoutLoader'
import { navItems, navKeyOf } from './navItems'

const brand = { key: 'overview', to: '/', title: 'Green SM', logoFull, logoCompact }
const startsCollapsed = () => matchMedia('(min-width: 49.625rem) and (max-width: 77.49rem)').matches

export function AppLayout() {
  const { account, proposals } = useLoaderData<typeof layoutLoader>()
  const now = useExpiryClock(proposals)
  const open = openProposals(proposals, now).length
  const items = useMemo(() => navItems(open), [open])
  const selectedKey = navKeyOf(useLocation().pathname)
  const loading = useNavigation().state === 'loading'
  const [collapsed, setCollapsed] = useState(startsCollapsed)
  const [drawerOpen, setDrawerOpen] = useState(false)

  useEffect(() => {
    if (!drawerOpen) return
    const close = (e: KeyboardEvent) => e.key === 'Escape' && setDrawerOpen(false)
    addEventListener('keydown', close)
    return () => removeEventListener('keydown', close)
  }, [drawerOpen])

  return (
    <ToastProvider>
      <div className="grid h-dvh grid-rows-[3.5rem_minmax(0,1fr)] md:grid-cols-[auto_minmax(0,1fr)] md:grid-rows-1">
        <header className="flex items-center gap-2 border-b border-line px-2 text-base font-semibold text-ink md:hidden">
          <button
            type="button"
            aria-label="Mở menu"
            aria-expanded={drawerOpen}
            className="grid size-10 place-items-center rounded-lg text-ink-soft hover:bg-hover"
            onClick={() => setDrawerOpen(true)}
          >
            <Icon name="menu" />
          </button>
          EV Fleet
        </header>
        <Sidebar
          brand={brand}
          account={{ name: account.name, detail: account.role }}
          items={items}
          selectedKey={selectedKey}
          collapsed={collapsed && !drawerOpen}
          onCollapse={drawerOpen ? undefined : setCollapsed}
          onSelect={() => setDrawerOpen(false)}
          className={clsx(
            'z-30 transition-[translate,visibility] duration-200 max-md:fixed max-md:inset-y-0 max-md:left-0 md:transition-none',
            !drawerOpen && 'max-md:invisible max-md:-translate-x-full',
          )}
        />
        {drawerOpen && (
          <button
            type="button"
            aria-label="Đóng menu"
            className="fixed inset-0 z-20 bg-ink/45 md:hidden"
            onClick={() => setDrawerOpen(false)}
          />
        )}
        {/* relative: giữ phần tử absolute (như sr-only) trong vùng cuộn này, nếu không cả trang có thêm thanh cuộn. */}
        <main className="relative min-w-0 overflow-y-auto" aria-busy={loading}>
          <Outlet />
        </main>
      </div>
    </ToastProvider>
  )
}
