import { api } from '@/lib/api'
import type {
  LiabilityExposureResponse,
  LiabilityQueryParams,
  ManagementDashboardResponse,
  PerformanceQueryParams,
  TeamPerformanceResponse,
  TeamWorkloadResponse,
} from '@/features/management/types'

export async function getDashboard(): Promise<ManagementDashboardResponse> {
  const { data } = await api.get<ManagementDashboardResponse>(
    '/management/dashboard',
  )
  return data
}

export async function getWorkload(): Promise<TeamWorkloadResponse> {
  const { data } = await api.get<TeamWorkloadResponse>('/management/workload')
  return data
}

export async function getPerformance(
  params: PerformanceQueryParams = {},
): Promise<TeamPerformanceResponse> {
  const query = new URLSearchParams()
  if (params.from) {
    query.set('from', params.from)
  }
  if (params.to) {
    query.set('to', params.to)
  }
  const { data } = await api.get<TeamPerformanceResponse>(
    '/management/performance',
    { params: query },
  )
  return data
}

export async function getLiabilityExposure(
  params: LiabilityQueryParams = {},
): Promise<LiabilityExposureResponse> {
  const query = new URLSearchParams()
  if (params.groupBy) {
    query.set('groupBy', params.groupBy)
  }
  if (params.market) {
    query.set('market', params.market)
  }
  if (params.claimType) {
    query.set('claimType', params.claimType)
  }
  const { data } = await api.get<LiabilityExposureResponse>(
    '/management/liability-exposure',
    { params: query },
  )
  return data
}
