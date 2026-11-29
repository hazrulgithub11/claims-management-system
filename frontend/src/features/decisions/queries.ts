import { useMutation, useQueryClient } from '@tanstack/react-query'
import { assignmentKeys } from '@/features/assignments/queries'
import { claimKeys } from '@/features/claims/queries'
import {
  approveClaim,
  rejectClaim,
  settleClaim,
} from '@/features/decisions/api'
import type {
  ApproveClaimRequest,
  RejectClaimRequest,
  SettleClaimRequest,
} from '@/features/decisions/types'
import { isConflictError, isForbiddenOrNotFoundError } from '@/lib/api'
import { QUERY_ROOTS } from '@/lib/queryClient'

function invalidateAfterDecision(
  queryClient: ReturnType<typeof useQueryClient>,
  claimId: number,
): void {
  void queryClient.invalidateQueries({ queryKey: claimKeys.detail(claimId) })
  void queryClient.invalidateQueries({ queryKey: claimKeys.timeline(claimId) })
  void queryClient.invalidateQueries({
    queryKey: claimKeys.infoRequests(claimId),
  })
  void queryClient.invalidateQueries({ queryKey: claimKeys.documents(claimId) })
  void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
  void queryClient.invalidateQueries({
    queryKey: assignmentKeys.history(claimId),
  })
  void queryClient.invalidateQueries({ queryKey: assignmentKeys.queueRoot })
  void queryClient.invalidateQueries({ queryKey: assignmentKeys.officers })
  void queryClient.invalidateQueries({ queryKey: QUERY_ROOTS.management })
}

export function useApproveClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: ApproveClaimRequest) =>
      approveClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      invalidateAfterDecision(queryClient, claimId)
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateAfterDecision(queryClient, claimId)
      }
    },
  })
}

export function useRejectClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload: RejectClaimRequest) => rejectClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      invalidateAfterDecision(queryClient, claimId)
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateAfterDecision(queryClient, claimId)
      }
    },
  })
}

export function useSettleClaim(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (payload?: SettleClaimRequest) => settleClaim(claimId, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(claimKeys.detail(claimId), updated)
      invalidateAfterDecision(queryClient, claimId)
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        invalidateAfterDecision(queryClient, claimId)
      }
    },
  })
}
