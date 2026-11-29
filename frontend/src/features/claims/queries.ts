import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import {
  getClaim,
  getClaimTimeline,
  getInformationRequests,
  getMarkets,
  listClaims,
  requestInformation,
  respondInformation,
  submitClaim,
  withdrawClaim,
} from '@/features/claims/api'
import type {
  ClaimFilters,
  CreateClaimRequest,
  RequestInformationRequest,
  RespondInformationRequest,
  WithdrawClaimRequest,
} from '@/features/claims/types'
import { isConflictError, isForbiddenOrNotFoundError } from '@/lib/api'

export const claimKeys = {
  all: ['claims'] as const,
  markets: ['config', 'markets'] as const,
  lists: () => [...claimKeys.all, 'list'] as const,
  list: (filters: ClaimFilters = {}) => [...claimKeys.lists(), filters] as const,
  details: () => [...claimKeys.all, 'detail'] as const,
  detail: (id: number) => [...claimKeys.details(), id] as const,
  timeline: (id: number) => [...claimKeys.detail(id), 'timeline'] as const,
  infoRequests: (id: number) =>
    [...claimKeys.detail(id), 'information-requests'] as const,
  documents: (id: number) => [...claimKeys.detail(id), 'documents'] as const,
}

export function useMarkets() {
  return useQuery({
    queryKey: claimKeys.markets,
    queryFn: getMarkets,
    staleTime: 5 * 60_000,
  })
}

export function useClaims(
  filters: ClaimFilters = {},
  options?: { enabled?: boolean; refetchInterval?: number | false },
) {
  return useQuery({
    queryKey: claimKeys.list(filters),
    queryFn: () => listClaims(filters),
    placeholderData: keepPreviousData,
    enabled: options?.enabled ?? true,
    refetchInterval: options?.refetchInterval ?? false,
  })
}

export function useClaim(id: number | undefined) {
  return useQuery({
    queryKey: id !== undefined ? claimKeys.detail(id) : claimKeys.details(),
    queryFn: () => getClaim(id as number),
    enabled: id !== undefined && Number.isFinite(id) && id > 0,
    refetchInterval: 30_000,
  })
}

export function useClaimTimeline(id: number | undefined) {
  return useQuery({
    queryKey: id !== undefined ? claimKeys.timeline(id) : claimKeys.details(),
    queryFn: () => getClaimTimeline(id as number),
    enabled: id !== undefined && Number.isFinite(id) && id > 0,
    refetchInterval: 30_000,
  })
}

export function useInformationRequests(id: number | undefined) {
  return useQuery({
    queryKey:
      id !== undefined ? claimKeys.infoRequests(id) : claimKeys.details(),
    queryFn: () => getInformationRequests(id as number),
    enabled: id !== undefined && Number.isFinite(id) && id > 0,
    refetchInterval: 30_000,
  })
}

export function useSubmitClaim() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: CreateClaimRequest) => submitClaim(payload),
    onSuccess: (created) => {
      queryClient.setQueryData(claimKeys.detail(created.id), created)
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
    },
  })
}

function invalidateClaimConflictState(
  queryClient: ReturnType<typeof useQueryClient>,
  claimId: number,
): void {
  void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
  void queryClient.invalidateQueries({
    queryKey: claimKeys.infoRequests(claimId),
  })
  void queryClient.invalidateQueries({
    queryKey: claimKeys.documents(claimId),
  })
  void queryClient.invalidateQueries({ queryKey: claimKeys.timeline(claimId) })
  void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
  void queryClient.invalidateQueries({ queryKey: ['assignments', 'queue'] })
  void queryClient.invalidateQueries({
    queryKey: ['assignments', 'history', claimId],
  })
  void queryClient.invalidateQueries({ queryKey: ['management'] })
}

export function useWithdrawClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: WithdrawClaimRequest) =>
      withdrawClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
      void queryClient.invalidateQueries({ queryKey: ['assignments', 'queue'] })
      void queryClient.invalidateQueries({ queryKey: ['management'] })
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateClaimConflictState(queryClient, claimId)
      }
    },
  })
}

export function useRequestInformation(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: RequestInformationRequest) =>
      requestInformation(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.infoRequests(claimId),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
      void queryClient.invalidateQueries({ queryKey: ['management'] })
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateClaimConflictState(queryClient, claimId)
      }
    },
  })
}

export function useRespondInformation(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: RespondInformationRequest) =>
      respondInformation(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.infoRequests(claimId),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.documents(claimId),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
      void queryClient.invalidateQueries({ queryKey: ['management'] })
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateClaimConflictState(queryClient, claimId)
      }
    },
  })
}
