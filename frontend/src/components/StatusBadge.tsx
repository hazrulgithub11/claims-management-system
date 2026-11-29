import { Badge } from '@/components/ui/badge'
import { cn } from '@/lib/utils'
import { CLAIM_STATUS_META } from '@/components/claimStatus'
import type { ClaimStatus } from '@/components/claimStatus'

interface StatusBadgeProps {
  status: ClaimStatus
  className?: string
}

export function StatusBadge({ status, className }: StatusBadgeProps) {
  const meta = CLAIM_STATUS_META[status]

  return (
    <Badge
      variant="outline"
      className={cn(
        'gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium',
        meta.badgeClassName,
        className,
      )}
    >
      <span
        aria-hidden="true"
        className={cn('size-1.5 rounded-full', meta.dotClassName)}
      />
      {meta.label}
    </Badge>
  )
}
