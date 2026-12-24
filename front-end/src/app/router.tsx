import { createBrowserRouter } from 'react-router'
import { decisionAction } from '@/features/proposals'
import { AppLayout } from './AppLayout'
import { layoutLoader } from './layoutLoader'
import { LoadingScreen } from './LoadingScreen'
import { RouteError } from './RouteError'
import { UnavailablePage } from './UnavailablePage'

export const router = createBrowserRouter([
  {
    path: '/',
    loader: layoutLoader,
    element: <AppLayout />,
    errorElement: <RouteError />,
    hydrateFallbackElement: <LoadingScreen />,
    children: [
      {
        // Lỗi của một trang chỉ thay phần nội dung, vẫn giữ thanh bên.
        errorElement: <RouteError />,
        children: [
          { index: true, lazy: () => import('@/features/overview') },
          { path: 'map', lazy: () => import('@/features/map') },
          { path: 'proposals/:proposalId/decision', action: decisionAction },
          { path: '*', element: <UnavailablePage /> },
        ],
      },
    ],
  },
])
