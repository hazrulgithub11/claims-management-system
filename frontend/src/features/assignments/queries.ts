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
import {
  isConflictError,
  isForbiddenOrNotFoundError,
  parseProblem,
} from '@/lib/api'
import { POLL_INTERVAL_MS, QUERY_ROOTS } from '@/lib/queryClient'

export const assignmentKeys = {
  all: QUERY_ROOTS.assignments,
  queueRoot: QUERY_ROOTS.queue,
  queue: (filters: QueueFilters = {}) =>
    [...assignmentKeys.queueRoot, filters] as const,
  history: (claimId: number) => QUERY_ROOTS.assignmentHistory(claimId),
  officers: QUERY_ROOTS.officers,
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
    refetchInterval: options?.refetchInterval ?? POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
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
    refetchInterval: POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
  })
}

export function useOfficers(options?: { enabled?: boolean }) {
  return useQuery({
    queryKey: assignmentKeys.officers,
    queryFn: listActiveOfficers,
    enabled: options?.enabled ?? true,
    staleTime: POLL_INTERVAL_MS,
  })
}

function invalidateAssignmentState(
  queryClient: ReturnType<typeof useQueryClient>,
  claimId: number,
): void {
  void queryClient.invalidateQueries({ queryKey: assignmentKeys.queueRoot })
  void queryClient.invalidateQueries({
    queryKey: assignmentKeys.history(claimId),
  })
  void queryClient.invalidateQueries({ queryKey: assignmentKeys.officers })
  void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
  void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
  void queryClient.invalidateQueries({ queryKey: claimKeys.timeline(claimId) })
  void queryClient.invalidateQueries({
    queryKey: claimKeys.infoRequests(claimId),
  })
  void queryClient.invalidateQueries({ queryKey: claimKeys.documents(claimId) })
  void queryClient.invalidateQueries({ queryKey: QUERY_ROOTS.management })
}

export function usePickUpClaim() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (claimId: number) => pickUpClaim(claimId),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(updated.id), updated)
      invalidateAssignmentState(queryClient, updated.id)
    },
    onError: (error, claimId) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateAssignmentState(queryClient, claimId)
      } else {
        void queryClient.invalidateQueries({
          queryKey: assignmentKeys.queueRoot,
        })
      }
    },
  })
}

export function useReleaseClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: ReleaseClaimRequest) => releaseClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      invalidateAssignmentState(queryClient, claimId)
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateAssignmentState(queryClient, claimId)
      }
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
      invalidateAssignmentState(queryClient, claimId)
    },
    onError: (error) => {
      const problem = parseProblem(error)
      if (
        isConflictError(error) ||
        isForbiddenOrNotFoundError(error) ||
        problem.code === 'INVALID_REASSIGNMENT_TARGET'
      ) {
        invalidateAssignmentState(queryClient, claimId)
      }
    },
  })
}
