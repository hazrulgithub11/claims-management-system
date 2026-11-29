import { QueryClient } from '@tanstack/react-query'
import { parseProblem } from '@/lib/api'

/**
 * Shared polling interval for live views (architecture.md §4.2, §10; ADR-0007).
 * Background tabs pause polling via refetchIntervalInBackground: false.
 */
export const POLL_INTERVAL_MS = 30_000

/**
 * Shared top-level query key prefixes used for cross-feature cache invalidation
 * without introducing circular imports between feature query modules.
 */
export const QUERY_ROOTS = {
  claims: ['claims'] as const,
  assignments: ['assignments'] as const,
  queue: ['assignments', 'queue'] as const,
  assignmentHistory: (claimId: number) =>
    ['assignments', 'history', claimId] as const,
  officers: ['users', 'officers'] as const,
  management: ['management'] as const,
}

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (failureCount, error) => {
        const status = parseProblem(error).status
        if (status >= 400 && status < 500) {
          return false
        }
        return failureCount < 1
      },
      refetchOnWindowFocus: true,
      refetchIntervalInBackground: false,
      staleTime: 10_000,
    },
  },
})
