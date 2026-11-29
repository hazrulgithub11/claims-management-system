import { QueryClient } from '@tanstack/react-query'
import { parseProblem } from '@/lib/api'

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
      staleTime: 10_000,
    },
  },
})
