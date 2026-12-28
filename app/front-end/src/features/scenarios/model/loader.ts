import type { LoaderFunctionArgs } from 'react-router'
import { toResult, type Result } from '@/shared/api/result'
import { GROUP_PAGE_SIZE, listCategories, type CategoryPage } from '@/features/categories'
import { listWards, type WardPage } from '@/features/wards'
import { listScenarioEvents } from '../api/scenarioEvents'
import { getScenario, listScenarios } from '../api/scenarios'
import { readScenarioQuery, scenarioListQuery, type ScenarioQueryState } from './adminQuery'
import type { ScenarioDetail, ScenarioEventPage, ScenarioPage } from './types'

export type ScenarioAdminData = {
  query: ScenarioQueryState
  page: Promise<Result<ScenarioPage>>
  /** Form cần danh sách phường để tick chọn vùng. */
  wards: Promise<Result<WardPage>>
  /** Nhãn tiếng Việt của bối cảnh, cho bộ lọc và form. */
  contexts: Promise<Result<CategoryPage>>
  /** Loại xe, cho bảng số xe trong form. */
  vehicleTypes: Promise<Result<CategoryPage>>
  /** Loại sự kiện, cho form sự kiện trong hộp thoại chi tiết. */
  eventTypes: Promise<Result<CategoryPage>>
  /** Hai cái dưới chỉ có khi URL đang mở một kịch bản. */
  detail?: Promise<Result<ScenarioDetail>>
  events?: Promise<Result<ScenarioEventPage>>
}

/** Trả thẳng promise, không await: trang hiện ngay, khung nào lỗi thì chỉ khung đó báo lỗi. */
export function loader({ request }: LoaderFunctionArgs): ScenarioAdminData {
  const { signal } = request
  const query = readScenarioQuery(new URL(request.url).searchParams)
  const data: ScenarioAdminData = {
    query,
    page: toResult(listScenarios(scenarioListQuery(query), signal)),
    wards: toResult(listWards(signal)),
    contexts: toResult(
      listCategories({ group: 'scenario_context', page_size: GROUP_PAGE_SIZE }, signal),
    ),
    vehicleTypes: toResult(
      listCategories({ group: 'vehicle_type', page_size: GROUP_PAGE_SIZE }, signal),
    ),
    eventTypes: toResult(
      listCategories({ group: 'scenario_event_type', page_size: GROUP_PAGE_SIZE }, signal),
    ),
  }
  if (query.scenario) {
    data.detail = toResult(getScenario(query.scenario, signal))
    data.events = toResult(
      listScenarioEvents({ scenario_id: query.scenario, page: 1, page_size: 100 }, signal),
    )
  }
  return data
}
