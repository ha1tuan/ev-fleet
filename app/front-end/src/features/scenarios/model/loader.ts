import type { LoaderFunctionArgs } from 'react-router'
import { toResult, type Result } from '@/shared/api/result'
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
  }
  if (query.scenario) {
    data.detail = toResult(getScenario(query.scenario, signal))
    data.events = toResult(
      listScenarioEvents({ scenario_id: query.scenario, page: 1, page_size: 100 }, signal),
    )
  }
  return data
}
