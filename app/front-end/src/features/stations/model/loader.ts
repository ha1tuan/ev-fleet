import type { LoaderFunctionArgs } from 'react-router'
import { toResult, type Result } from '@/shared/api/result'
import { getStation, listStations } from '../api/stations'
import { adminListQuery, findGroup, readAdminQuery, type AdminGroup, type AdminQuery } from './adminQuery'
import type { StationDetail, StationPage } from './types'

export type AdminData = {
  group: AdminGroup
  query: AdminQuery
  page: Promise<Result<StationPage>>
  /** Chỉ có khi URL đang mở một trạm. */
  detail?: Promise<Result<StationDetail>>
}

/** Đường dẫn lạ thì báo 404 thay vì hiện trang trống. */
export async function loader({ params, request }: LoaderFunctionArgs): Promise<AdminData> {
  const group = findGroup(params.category)
  if (!group) throw new Response('Không có nhóm trạm này', { status: 404 })

  const { signal } = request
  const query = readAdminQuery(new URL(request.url).searchParams)
  const data: AdminData = {
    group,
    query,
    page: toResult(listStations(adminListQuery(group, query), signal)),
  }
  if (query.station) data.detail = toResult(getStation(query.station, signal))
  return data
}
