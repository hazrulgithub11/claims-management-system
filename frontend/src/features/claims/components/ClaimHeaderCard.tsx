import { Ban, CheckCircle2, XCircle } from 'lucide-react'
import { Money } from '@/components/Money'
import { StatusBadge } from '@/components/StatusBadge'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { formatClaimType } from '@/features/claims/types'
import type { ClaimDetail } from '@/features/claims/types'
import { formatDate, formatDateTime } from '@/lib/format'

interface ClaimHeaderCardProps {
  claim: ClaimDetail
  showClaimant?: boolean
}

export function ClaimHeaderCard({
  claim,
  showClaimant = false,
}: ClaimHeaderCardProps) {
  const handlerLabel = claim.currentOfficer?.name ?? 'Unassigned (in queue)'

  return (
    <Card>
      <CardHeader className="flex flex-col gap-2 border-b sm:flex-row sm:items-center sm:justify-between">
        <div>
          <CardTitle>Claim Summary</CardTitle>
          <CardDescription>
            Reference {claim.claimReference} · Last updated{' '}
            {formatDateTime(claim.updatedAt)}
          </CardDescription>
        </div>
        <StatusBadge status={claim.status} />
      </CardHeader>

      <CardContent className="space-y-5">
        {/* Core metadata grid */}
        <dl className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Claim Type
            </dt>
            <dd className="text-sm font-medium text-foreground">
              {formatClaimType(claim.claimType)}
            </dd>
          </div>

          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Market & Currency
            </dt>
            <dd className="text-sm font-medium text-foreground">
              {claim.market} ({claim.currency})
            </dd>
          </div>

          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Incident Date
            </dt>
            <dd className="text-sm font-medium text-foreground tabular-nums">
              {formatDate(claim.incidentDate)}
            </dd>
          </div>

          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Estimated Loss
            </dt>
            <dd className="text-sm font-semibold text-foreground">
              <Money amount={claim.estimatedLoss} currency={claim.currency} />
            </dd>
          </div>

          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Settlement Amount
            </dt>
            <dd className="text-sm font-semibold text-foreground">
              {claim.settlementAmount ? (
                <Money
                  amount={claim.settlementAmount}
                  currency={claim.currency}
                />
              ) : (
                <span className="font-normal text-muted-foreground">—</span>
              )}
              {claim.settledAt ? (
                <span className="block text-xs font-normal text-muted-foreground">
                  Settled {formatDateTime(claim.settledAt)}
                </span>
              ) : null}
            </dd>
          </div>

          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Handler
            </dt>
            <dd className="text-sm font-medium text-foreground">
              {handlerLabel}
            </dd>
          </div>

          {showClaimant ? (
            <div className="space-y-0.5">
              <dt className="text-xs font-medium text-muted-foreground">
                Claimant
              </dt>
              <dd className="text-sm font-medium text-foreground">
                {claim.claimant.name}
              </dd>
            </div>
          ) : null}

          <div className="space-y-0.5">
            <dt className="text-xs font-medium text-muted-foreground">
              Submitted
            </dt>
            <dd className="text-sm text-foreground tabular-nums">
              {formatDateTime(claim.createdAt)}
            </dd>
          </div>
        </dl>

        {/* Incident description */}
        <div className="space-y-1.5 border-t pt-4">
          <h3 className="text-xs font-medium tracking-wide text-muted-foreground uppercase">
            Incident Description
          </h3>
          <p className="whitespace-pre-wrap text-sm leading-relaxed text-foreground">
            {claim.incidentDescription}
          </p>
        </div>

        {/* Decision block when decided */}
        {claim.decision ? (
          <div
            className={
              claim.decision.decision === 'APPROVED'
                ? 'space-y-2 rounded-lg border border-emerald-200 bg-emerald-50/60 p-4'
                : 'space-y-2 rounded-lg border border-rose-200 bg-rose-50/60 p-4'
            }
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                {claim.decision.decision === 'APPROVED' ? (
                  <CheckCircle2 className="size-4 text-emerald-700" />
                ) : (
                  <XCircle className="size-4 text-rose-700" />
                )}
                <h3 className="text-sm font-semibold text-foreground">
                  {claim.decision.decision === 'APPROVED'
                    ? 'Claim Approved'
                    : 'Claim Rejected'}
                </h3>
              </div>
              <span className="text-xs text-muted-foreground tabular-nums">
                {formatDateTime(claim.decision.decidedAt)}
              </span>
            </div>

            {claim.decision.settlementAmount ? (
              <p className="text-sm text-foreground">
                Approved settlement amount:{' '}
                <Money
                  amount={claim.decision.settlementAmount}
                  currency={claim.currency}
                  className="font-semibold"
                />
              </p>
            ) : null}

            {claim.decision.reason ? (
              <p className="whitespace-pre-wrap text-sm text-foreground/90">
                {claim.decision.reason}
              </p>
            ) : null}

            {claim.decision.decidedBy ? (
              <p className="text-xs text-muted-foreground">
                Decided by {claim.decision.decidedBy.name} (
                {claim.decision.decidedByRole === 'MANAGER'
                  ? 'Manager'
                  : 'Claims Officer'}
                )
              </p>
            ) : null}
          </div>
        ) : null}

        {/* Withdrawal block when withdrawn */}
        {claim.status === 'WITHDRAWN' ? (
          <div className="space-y-1.5 rounded-lg border border-slate-200 bg-slate-50 p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Ban className="size-4 text-slate-600" />
                <h3 className="text-sm font-semibold text-foreground">
                  Claim Withdrawn
                </h3>
              </div>
              {claim.withdrawnAt ? (
                <span className="text-xs text-muted-foreground tabular-nums">
                  {formatDateTime(claim.withdrawnAt)}
                </span>
              ) : null}
            </div>
            {claim.withdrawalReason ? (
              <p className="whitespace-pre-wrap text-sm text-foreground/90">
                {claim.withdrawalReason}
              </p>
            ) : null}
          </div>
        ) : null}
      </CardContent>
    </Card>
  )
}
