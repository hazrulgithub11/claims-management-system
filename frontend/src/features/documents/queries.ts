import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { claimKeys } from '@/features/claims/queries'
import { listDocuments, uploadDocument } from '@/features/documents/api'
import { isConflictError, isForbiddenOrNotFoundError } from '@/lib/api'
import { POLL_INTERVAL_MS, QUERY_ROOTS } from '@/lib/queryClient'

export const documentKeys = {
  list: (claimId: number) => claimKeys.documents(claimId),
}

export function useClaimDocuments(claimId: number | undefined) {
  return useQuery({
    queryKey:
      claimId !== undefined
        ? documentKeys.list(claimId)
        : (['claims', 'documents'] as const),
    queryFn: () => listDocuments(claimId as number),
    enabled: claimId !== undefined && Number.isFinite(claimId) && claimId > 0,
    refetchInterval: POLL_INTERVAL_MS,
    refetchIntervalInBackground: false,
  })
}

export function useUploadDocument(claimId: number) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (file: File) => uploadDocument(claimId, file),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: documentKeys.list(claimId),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(claimId),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(claimId),
      })
      void queryClient.invalidateQueries({
        queryKey: claimKeys.infoRequests(claimId),
      })
      void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
    },
    onError: (error) => {
      if (isConflictError(error) || isForbiddenOrNotFoundError(error)) {
        void queryClient.invalidateQueries({
          queryKey: documentKeys.list(claimId),
        })
        void queryClient.invalidateQueries({
          queryKey: claimKeys.detail(claimId),
        })
        void queryClient.invalidateQueries({
          queryKey: claimKeys.timeline(claimId),
        })
        void queryClient.invalidateQueries({
          queryKey: claimKeys.infoRequests(claimId),
        })
        void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
        void queryClient.invalidateQueries({ queryKey: QUERY_ROOTS.queue })
        void queryClient.invalidateQueries({ queryKey: QUERY_ROOTS.management })
      }
    },
  })
}
