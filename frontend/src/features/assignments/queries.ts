import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import {
  getClaimAssignments,
  getQueue,
  listActiveOfficers,
  pickUpClaim,
  reassignClaim,
  releaseClaim,
} from '@/features/assignments/api'
import type {
  QueueFilters,
  ReassignClaimRequest,
  ReleaseClaimRequest,
} from '@/features/assignments/types'
import { claimKeys } from '@/features/claims/queries'

export const assignmentKeys = {
  all: ['assignments'] as const,
  queueRoot: ['assignments', 'queue'] as const,
  queue: (filters: QueueFilters = {}) =>
    [...assignmentKeys.queueRoot, filters] as const,
  history: (claimId: number) =>
    [...assignmentKeys.all, 'history', claimId] as const,
  officers: ['users', 'officers'] as const,
}

export function useQueue(
  filters: QueueFilters = {},
  options?: { enabled?: boolean; refetchInterval?: number | false },
) {
  return useQuery({
    queryKey: assignmentKeys.queue(filters),
    queryFn: () => getQueue(filters),
    placeholderData: keepPreviousData,
    enabled: options?.enabled ?? true,
    refetchInterval: options?.refetchInterval ?? false,
  })
}

export function useClaimAssignments(claimId: number | undefined) {
  return useQuery({
    queryKey:
      claimId !== undefined
        ? assignmentKeys.history(claimId)
        : assignmentKeys.all,
    queryFn: () => getClaimAssignments(claimId as number),
    enabled: claimId !== undefined && Number.isFinite(claimId) && claimId > 0,
    refetchInterval: 30_000,
  })
}

export function useOfficers(options?: { enabled?: boolean }) {
  return useQuery({
    queryKey: assignmentKeys.officers,
    queryFn: listActiveOfficers,
    enabled: options?.enabled ?? true,
    staleTime: 30_000,
  })
}

export function usePickUpClaim() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (claimId: number) => pickUpClaim(claimId),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(updated.id), updated)
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.queueRoot })
      void queryClient.invalidateQueries({
        queryKey: assignmentKeys.history(updated.id),
      })
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.officers })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(updated.id),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(updated.id),
      })
      void queryClient.invalidateQueries({ queryKey: ['management'] })
    },
    onError: () => {
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.queueRoot })
    },
  })
}

export function useReleaseClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: ReleaseClaimRequest) => releaseClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.queueRoot })
      void queryClient.invalidateQueries({
        queryKey: assignmentKeys.history(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.officers })
      void queryClient.invalidateQueries({ queryKey: ['management'] })
    },
  })
}

export function useReassignClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: ReassignClaimRequest) =>
      reassignClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
      void queryClient.invalidateQueries({
        queryKey: assignmentKeys.history(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.officers })
      void queryClient.invalidateQueries({ queryKey: ['management'] })
    },
  })
}
