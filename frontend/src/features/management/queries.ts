import { keepPreviousData, useQuery } from '@tanstack/react-query'
import {
  getDashboard,
  getLiabilityExposure,
  getPerformance,
  getWorkload,
} from '@/features/management/api'
import type {
  LiabilityQueryParams,
  PerformanceQueryParams,
} from '@/features/management/types'
import { POLL_INTERVAL_MS, QUERY_ROOTS } from '@/lib/queryClient'

export const managementKeys = {
  all: QUERY_ROOTS.management,
  dashboard: () => [...managementKeys.all, 'dashboard'] as const,
  workload: () => [...managementKeys.all, 'workload'] as const,
  performance: (params: PerformanceQueryParams = {}) =>
    [...managementKeys.all, 'performance', params] as const,
  liability: (params: LiabilityQueryParams = {}) =>
    [...managementKeys.all, 'liability-exposure', params] as const,
}

export function useDashboard() {
  return useQuery({
    queryKey: managementKeys.dashboard(),
    queryFn: getDashboard,
    refetchInterval: POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
  })
}

export function useWorkload() {
  return useQuery({
    queryKey: managementKeys.workload(),
    queryFn: getWorkload,
    refetchInterval: POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
  })
}

export function usePerformance(params: PerformanceQueryParams = {}) {
  return useQuery({
    queryKey: managementKeys.performance(params),
    queryFn: () => getPerformance(params),
    placeholderData: keepPreviousData,
    refetchInterval: POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
  })
}

export function useLiabilityExposure(params: LiabilityQueryParams = {}) {
  return useQuery({
    queryKey: managementKeys.liability(params),
    queryFn: () => getLiabilityExposure(params),
    placeholderData: keepPreviousData,
    refetchInterval: POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
  })
}
