import { UserCheck } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Badge } from '@/components/ui/badge'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { useClaimAssignments } from '@/features/assignments/queries'
import type { AssignmentStatus } from '@/features/assignments/types'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

interface AssignmentHistorySectionProps {
  claimId: number
}

const ASSIGNMENT_STATUS_META: Record<
  AssignmentStatus,
  { label: string; className: string }
> = {
  ACTIVE: {
    label: 'Active',
    className: 'border-emerald-200 bg-emerald-50 text-emerald-800',
  },
  RELEASED: {
    label: 'Released',
    className: 'border-amber-200 bg-amber-50 text-amber-800',
  },
  REASSIGNED: {
    label: 'Reassigned',
    className: 'border-sky-200 bg-sky-50 text-sky-800',
  },
  COMPLETED: {
    label: 'Completed',
    className: 'border-slate-200 bg-slate-100 text-slate-700',
  },
}

export function AssignmentHistorySection({
  claimId,
}: AssignmentHistorySectionProps) {
  const assignmentsQuery = useClaimAssignments(claimId)
  const assignments = assignmentsQuery.data ?? []

  return (
    <Card>
      <CardHeader>
        <CardTitle>Assignment History</CardTitle>
        <CardDescription>
          Record of officers assigned to this claim, most recent first.
        </CardDescription>
      </CardHeader>

      <CardContent>
        {assignmentsQuery.isPending ? (
          <div className="space-y-3">
            {Array.from({ length: 2 }).map((_, index) => (
              <Skeleton key={index} className="h-20 w-full" />
            ))}
          </div>
        ) : assignmentsQuery.isError ? (
          <ErrorState
            error={assignmentsQuery.error}
            onRetry={() => {
              void assignmentsQuery.refetch()
            }}
          />
        ) : assignments.length === 0 ? (
          <EmptyState
            icon={UserCheck}
            title="No assignments yet"
            description="This claim has not been picked up by a claims officer yet."
          />
        ) : (
          <ol className="space-y-3">
            {assignments.map((entry) => {
              const statusMeta = ASSIGNMENT_STATUS_META[entry.assignmentStatus]
              const isSelfAssigned =
                entry.officer.id !== null &&
                entry.assignedBy.id !== null &&
                entry.officer.id === entry.assignedBy.id

              return (
                <li
                  key={entry.id}
                  className="rounded-lg border border-border bg-card p-3.5 text-sm"
                >
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="space-y-0.5">
                      <p className="font-medium text-foreground">
                        {entry.officer.name}
                      </p>
                      <p className="text-xs text-muted-foreground">
                        {isSelfAssigned
                          ? 'Self-assigned from queue'
                          : `Assigned by ${entry.assignedBy.name}`}
                      </p>
                    </div>
                    <Badge
                      variant="outline"
                      className={cn('font-medium', statusMeta.className)}
                    >
                      {statusMeta.label}
                    </Badge>
                  </div>

                  <div className="mt-2.5 flex flex-wrap gap-x-5 gap-y-1 text-xs text-muted-foreground tabular-nums">
                    <span>Assigned: {formatDateTime(entry.assignedAt)}</span>
                    {entry.releasedAt ? (
                      <span>Ended: {formatDateTime(entry.releasedAt)}</span>
                    ) : null}
                  </div>

                  {entry.releaseReason ? (
                    <div className="mt-2.5 rounded-md border border-border/70 bg-muted/40 px-3 py-2 text-xs text-foreground">
                      <span className="font-medium text-muted-foreground">
                        {entry.assignmentStatus === 'REASSIGNED'
                          ? 'Reassignment reason: '
                          : 'Release reason: '}
                      </span>
                      <span className="whitespace-pre-wrap">
                        {entry.releaseReason}
                      </span>
                    </div>
                  ) : null}
                </li>
              )
            })}
          </ol>
        )}
      </CardContent>
    </Card>
  )
}
