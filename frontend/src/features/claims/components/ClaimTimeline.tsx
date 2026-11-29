import {
  ArrowLeftRight,
  Ban,
  CheckCircle2,
  Clock,
  FileCheck,
  FilePlus2,
  FileUp,
  HelpCircle,
  MessageSquareReply,
  RotateCcw,
  UserCheck,
  XCircle,
} from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Skeleton } from '@/components/ui/skeleton'
import type { TimelineEvent } from '@/features/claims/types'
import { formatDateTime, formatMoney } from '@/lib/format'
import { cn } from '@/lib/utils'

interface TimelineActionVisual {
  label: string
  icon: LucideIcon
  iconClassName: string
}

const DEFAULT_VISUAL: TimelineActionVisual = {
  label: 'Update',
  icon: Clock,
  iconClassName: 'border-border bg-muted text-muted-foreground',
}

const ACTION_VISUALS: Record<string, TimelineActionVisual> = {
  CLAIM_SUBMITTED: {
    label: 'Submitted',
    icon: FilePlus2,
    iconClassName: 'border-amber-200 bg-amber-50 text-amber-700',
  },
  DOCUMENT_UPLOADED: {
    label: 'Document',
    icon: FileUp,
    iconClassName: 'border-slate-200 bg-slate-50 text-slate-700',
  },
  CLAIM_ASSIGNED: {
    label: 'Assigned',
    icon: UserCheck,
    iconClassName: 'border-sky-200 bg-sky-50 text-sky-700',
  },
  CLAIM_RELEASED: {
    label: 'Released',
    icon: RotateCcw,
    iconClassName: 'border-amber-200 bg-amber-50 text-amber-700',
  },
  CLAIM_REASSIGNED: {
    label: 'Reassigned',
    icon: ArrowLeftRight,
    iconClassName: 'border-sky-200 bg-sky-50 text-sky-700',
  },
  INFORMATION_REQUESTED: {
    label: 'Info Requested',
    icon: HelpCircle,
    iconClassName: 'border-orange-200 bg-orange-50 text-orange-700',
  },
  INFORMATION_PROVIDED: {
    label: 'Info Provided',
    icon: MessageSquareReply,
    iconClassName: 'border-sky-200 bg-sky-50 text-sky-700',
  },
  CLAIM_APPROVED: {
    label: 'Approved',
    icon: CheckCircle2,
    iconClassName: 'border-emerald-200 bg-emerald-50 text-emerald-700',
  },
  CLAIM_REJECTED: {
    label: 'Rejected',
    icon: XCircle,
    iconClassName: 'border-rose-200 bg-rose-50 text-rose-700',
  },
  CLAIM_SETTLED: {
    label: 'Settled',
    icon: FileCheck,
    iconClassName: 'border-teal-200 bg-teal-50 text-teal-700',
  },
  CLAIM_WITHDRAWN: {
    label: 'Withdrawn',
    icon: Ban,
    iconClassName: 'border-slate-200 bg-slate-100 text-slate-700',
  },
}

function readStringDetail(
  details: Record<string, unknown>,
  key: string,
): string | null {
  const value = details[key]
  if (typeof value === 'string' && value.trim() !== '') {
    return value.trim()
  }
  return null
}

function readDocumentIdsCount(details: Record<string, unknown>): number {
  const value = details.documentIds
  return Array.isArray(value) ? value.length : 0
}

interface ClaimTimelineProps {
  events?: readonly TimelineEvent[]
  currency?: string
  isPending?: boolean
  isError?: boolean
  error?: unknown
  onRetry?: () => void
}

export function ClaimTimeline({
  events,
  currency,
  isPending = false,
  isError = false,
  error,
  onRetry,
}: ClaimTimelineProps) {
  if (isPending) {
    return (
      <div className="space-y-4">
        {Array.from({ length: 4 }).map((_, index) => (
          <div key={index} className="flex gap-3">
            <Skeleton className="size-8 shrink-0 rounded-full" />
            <div className="flex-1 space-y-1.5">
              <Skeleton className="h-4 w-3/4" />
              <Skeleton className="h-3 w-1/2" />
            </div>
          </div>
        ))}
      </div>
    )
  }

  if (isError) {
    return <ErrorState error={error} onRetry={onRetry} />
  }

  if (!events || events.length === 0) {
    return (
      <EmptyState
        icon={Clock}
        title="No timeline activity yet"
        description="Updates and decisions on this claim will appear here in chronological order."
        className="py-8"
      />
    )
  }

  return (
    <ol className="relative space-y-5 before:absolute before:top-4 before:bottom-4 before:left-4 before:w-px before:bg-border">
      {events.map((event) => {
        const visual = ACTION_VISUALS[event.action] ?? DEFAULT_VISUAL
        const Icon = visual.icon
        const reason = readStringDetail(event.details, 'reason')
        const message = readStringDetail(event.details, 'message')
        const note = readStringDetail(event.details, 'note')
        const estimatedLoss =
          event.action === 'CLAIM_SUBMITTED'
            ? readStringDetail(event.details, 'estimatedLoss')
            : null
        const linkedDocCount =
          event.action === 'INFORMATION_PROVIDED'
            ? readDocumentIdsCount(event.details)
            : 0

        return (
          <li key={event.id} className="relative flex gap-3.5 pl-0">
            <div
              className={cn(
                'relative z-10 flex size-8 shrink-0 items-center justify-center rounded-full border',
                visual.iconClassName,
              )}
            >
              <Icon className="size-3.5" />
            </div>

            <div className="min-w-0 flex-1 space-y-1 pt-0.5">
              <div className="flex flex-wrap items-baseline justify-between gap-x-2 gap-y-0.5">
                <p className="text-sm font-medium text-foreground">
                  {event.summary}
                </p>
                <time
                  dateTime={event.at}
                  className="text-xs text-muted-foreground tabular-nums"
                >
                  {formatDateTime(event.at)}
                </time>
              </div>

              <p className="text-xs text-muted-foreground">
                {event.actor.name} · {visual.label}
              </p>

              {estimatedLoss && currency ? (
                <p className="text-xs text-muted-foreground">
                  Estimated loss:{' '}
                  <span className="font-medium text-foreground tabular-nums">
                    {formatMoney(estimatedLoss, currency)}
                  </span>
                </p>
              ) : null}

              {message ? (
                <p className="mt-1.5 rounded-md border bg-muted/30 px-3 py-2 whitespace-pre-wrap text-xs text-foreground">
                  {message}
                </p>
              ) : null}

              {reason ? (
                <p className="mt-1.5 rounded-md border bg-muted/30 px-3 py-2 whitespace-pre-wrap text-xs text-foreground">
                  <span className="font-medium">Reason: </span>
                  {reason}
                </p>
              ) : null}

              {note ? (
                <p className="mt-1.5 rounded-md border bg-muted/30 px-3 py-2 whitespace-pre-wrap text-xs text-foreground">
                  <span className="font-medium">Note: </span>
                  {note}
                </p>
              ) : null}

              {linkedDocCount > 0 ? (
                <p className="text-xs text-muted-foreground">
                  Attached {linkedDocCount}{' '}
                  {linkedDocCount === 1 ? 'document' : 'documents'}
                </p>
              ) : null}
            </div>
          </li>
        )
      })}
    </ol>
  )
}
