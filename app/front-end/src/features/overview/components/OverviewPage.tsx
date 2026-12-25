import { useMemo } from 'react'
import { useLoaderData } from 'react-router'
import { DemandChart } from '@/features/demand'
import { joinProposals, openProposals, ProposalList, useExpiryClock } from '@/features/proposals'
import { batteryBand, LOW_PCT } from '@/features/vehicles'
import { formatClock, formatDate } from '@/shared/lib/format'
import type { loader } from '../model/loader'
import { BusyStations } from './BusyStations'
import { FleetBattery } from './FleetBattery'

export function OverviewPage() {
  const { vehicles, busyStations, proposals, forecast, loadedAt } = useLoaderData<typeof loader>()
  const now = useExpiryClock(proposals)
  const views = useMemo(() => joinProposals(proposals, vehicles), [proposals, vehicles])
  const low = vehicles.filter((v) => batteryBand(v.battery_pct) === 'low').length
  const open = openProposals(proposals, now).length

  return (
    <div className="mx-auto max-w-7xl px-4 pt-5 pb-12 md:px-8 md:pt-8 md:pb-16">
      <header>
        <h1 className="text-2xl font-bold text-balance md:text-3xl">
          {low} xe dưới {LOW_PCT}% pin, {open > 0 ? `${open} đề xuất đang chờ duyệt` : 'không còn đề xuất chờ duyệt'}
        </h1>
        <p className="mt-1">
          Xe, đề xuất và nhu cầu là dữ liệu mẫu, cập nhật lúc {formatClock(loadedAt)} ngày {formatDate(loadedAt)}
        </p>
      </header>
      <FleetBattery vehicles={vehicles} />
      <div className="mt-10 grid border-t border-line lg:grid-cols-[minmax(0,1.45fr)_minmax(0,1fr)]">
        <section aria-labelledby="proposals-title" className="pt-7 lg:pr-8">
          <h2 id="proposals-title" className="text-xl font-bold">
            Đề xuất chờ duyệt
          </h2>
          <ProposalList views={views} now={now} />
        </section>
        <div className="mt-7 border-t border-line pt-7 lg:mt-0 lg:border-t-0 lg:border-l lg:pl-8">
          <section aria-labelledby="stations-title">
            <h2 id="stations-title" className="mb-3 text-xl font-bold">
              Trạm sắp hết chỗ
            </h2>
            <BusyStations initial={busyStations} />
          </section>
          <section aria-labelledby="demand-title" className="mt-9 border-t border-line pt-7">
            <h2 id="demand-title" className="mb-3 text-xl font-bold">
              Nhu cầu trụ sạc 6 giờ tới
            </h2>
            <DemandChart forecast={forecast} />
          </section>
        </div>
      </div>
    </div>
  )
}
