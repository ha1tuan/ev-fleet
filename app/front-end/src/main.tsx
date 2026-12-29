import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App as AntApp, ConfigProvider } from 'antd'
import viVN from 'antd/locale/vi_VN'
import { RouterProvider } from 'react-router/dom'
import { antdTheme } from './app/antdTheme'
import { router } from './app/router'
import './app/global.css'

// AntApp cho message, notification và Modal.confirm dùng đúng theme; locale vi cho ngày và chữ sẵn.
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ConfigProvider theme={antdTheme} locale={viVN}>
      <AntApp>
        <RouterProvider router={router} />
      </AntApp>
    </ConfigProvider>
  </StrictMode>,
)
