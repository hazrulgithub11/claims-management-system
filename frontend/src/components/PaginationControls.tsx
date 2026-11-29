import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'

interface PaginationControlsProps {
  page: number
  totalPages: number
  totalElements: number
  size: number
  onPageChange: (nextPage: number) => void
  isFetching?: boolean
}

export function PaginationControls({
  page,
  totalPages,
  totalElements,
  size,
  onPageChange,
  isFetching = false,
}: PaginationControlsProps) {
  if (totalElements === 0) {
    return null
  }

  const startItem = page * size + 1
  const endItem = Math.min((page + 1) * size, totalElements)
  const safeTotalPages = Math.max(totalPages, 1)

  return (
    <div className="flex flex-col items-center justify-between gap-3 border-t pt-4 text-sm text-muted-foreground sm:flex-row">
      <p className="tabular-nums">
        Showing <span className="font-medium text-foreground">{startItem}</span>
        –<span className="font-medium text-foreground">{endItem}</span> of{' '}
        <span className="font-medium text-foreground">{totalElements}</span>
      </p>

      <div className="flex items-center gap-2">
        <Button
          variant="outline"
          size="sm"
          disabled={page <= 0 || isFetching}
          onClick={() => onPageChange(page - 1)}
        >
          <ChevronLeft className="size-4" />
          Previous
        </Button>
        <span className="px-2 text-xs font-medium tabular-nums">
          Page {page + 1} of {safeTotalPages}
        </span>
        <Button
          variant="outline"
          size="sm"
          disabled={page + 1 >= safeTotalPages || isFetching}
          onClick={() => onPageChange(page + 1)}
        >
          Next
          <ChevronRight className="size-4" />
        </Button>
      </div>
    </div>
  )
}
