import { Link } from 'react-router'
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  Clock,
  FilePlus2,
  FileText,
  Hourglass,
} from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Money } from '@/components/Money'
import { PageHeader } from '@/components/PageHeader'
import { StatusBadge } from '@/components/StatusBadge'
import { buttonVariants } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { useAuth } from '@/features/auth/authContext'
import { useClaims } from '@/features/claims/queries'
import { formatClaimType } from '@/features/claims/types'
import { formatDate } from '@/lib/format'
import { cn } from '@/lib/utils'

function OverviewSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        {Array.from({ length: 5 }).map((_, index) => (
          <Card key={index}>
            <CardHeader className="pb-2">
              <Skeleton className="h-4 w-24" />
            </CardHeader>
            <CardContent className="space-y-2">
              <Skeleton className="h-7 w-12" />
              <Skeleton className="h-3 w-28" />
            </CardContent>
          </Card>
        ))}
      </div>
      <Card>
        <CardHeader>
          <Skeleton className="h-5 w-36" />
          <Skeleton className="h-4 w-56" />
        </CardHeader>
        <CardContent className="space-y-3">
          {Array.from({ length: 4 }).map((_, index) => (
            <Skeleton key={index} className="h-10 w-full" />
          ))}
        </CardContent>
      </Card>
    </div>
  )
}

export function ClaimantOverviewPage() {
  const { user } = useAuth()
  const claimsQuery = useClaims(
    { page: 0, size: 100, sort: 'createdAt,desc' },
    { refetchInterval: 30_000 },
  )

  const claims = claimsQuery.data?.content ?? []
  const totalClaims = claimsQuery.data?.totalElements ?? 0

  const pendingCount = claims.filter(
    (claim) => claim.status === 'PENDING_ASSIGNMENT',
  ).length
  const underReviewCount = claims.filter(
    (claim) => claim.status === 'UNDER_REVIEW',
  ).length
  const actionNeededClaims = claims.filter(
    (claim) => claim.status === 'INFORMATION_REQUESTED',
  )
  const inProgressCount = underReviewCount + actionNeededClaims.length
  const approvedCount = claims.filter(
    (claim) => claim.status === 'APPROVED',
  ).length
  const settledCount = claims.filter(
    (claim) => claim.status === 'SETTLED',
  ).length
  const rejectedCount = claims.filter(
    (claim) => claim.status === 'REJECTED',
  ).length
  const decidedOrSettledCount = approvedCount + settledCount + rejectedCount

  const recentClaims = claims.slice(0, 5)

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Welcome back${user?.name ? `, ${user.name.split(' ')[0]}` : ''}`}
        description="Track the status of your insurance claims and respond to requests."
        actions={
          <Link
            to="/claimant/claims/new"
            className={buttonVariants({ size: 'default' })}
          >
            <FilePlus2 className="size-4" />
            Submit New Claim
          </Link>
        }
      />

      {claimsQuery.isPending ? (
        <OverviewSkeleton />
      ) : claimsQuery.isError ? (
        <ErrorState
          error={claimsQuery.error}
          onRetry={() => {
            void claimsQuery.refetch()
          }}
        />
      ) : (
        <>
          {actionNeededClaims.length > 0 ? (
            <Card className="border-orange-200 bg-orange-50/70 ring-orange-200/70">
              <CardHeader className="pb-2">
                <div className="flex items-start gap-2.5">
                  <AlertCircle className="mt-0.5 size-5 shrink-0 text-orange-700" />
                  <div className="space-y-1">
                    <CardTitle className="text-orange-950">
                      Action needed on {actionNeededClaims.length}{' '}
                      {actionNeededClaims.length === 1 ? 'claim' : 'claims'}
                    </CardTitle>
                    <CardDescription className="text-orange-900/80">
                      A claims officer has requested additional information
                      before assessment can continue.
                    </CardDescription>
                  </div>
                </div>
              </CardHeader>
              <CardContent className="space-y-2">
                {actionNeededClaims.map((claim) => (
                  <div
                    key={claim.id}
                    className="flex flex-col justify-between gap-2 rounded-lg border border-orange-200/80 bg-background px-3.5 py-2.5 sm:flex-row sm:items-center"
                  >
                    <div className="min-w-0">
                      <p className="text-sm font-medium text-foreground">
                        {claim.claimReference}{' '}
                        <span className="font-normal text-muted-foreground">
                          · {formatClaimType(claim.claimType)} ({claim.market})
                        </span>
                      </p>
                      <p className="text-xs text-muted-foreground">
                        Updated {formatDate(claim.updatedAt)} · Estimated loss{' '}
                        <Money
                          amount={claim.estimatedLoss}
                          currency={claim.currency}
                        />
                      </p>
                    </div>
                    <Link
                      to={`/claimant/claims/${claim.id}`}
                      className={cn(
                        buttonVariants({ variant: 'default', size: 'sm' }),
                        'shrink-0',
                      )}
                    >
                      Respond now
                      <ArrowRight className="size-3.5" />
                    </Link>
                  </div>
                ))}
              </CardContent>
            </Card>
          ) : null}

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Total Claims</CardDescription>
                <FileText className="size-4 text-muted-foreground" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {totalClaims}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  All submitted claims
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Pending Assignment</CardDescription>
                <Hourglass className="size-4 text-amber-600" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {pendingCount}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Waiting for an officer
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>In Progress</CardDescription>
                <Clock className="size-4 text-sky-600" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {inProgressCount}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Under review or info requested
                </p>
              </CardContent>
            </Card>

            <Card
              className={
                actionNeededClaims.length > 0
                  ? 'border-orange-200 ring-orange-200'
                  : undefined
              }
            >
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Action Needed</CardDescription>
                <AlertCircle
                  className={cn(
                    'size-4',
                    actionNeededClaims.length > 0
                      ? 'text-orange-600'
                      : 'text-muted-foreground',
                  )}
                />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {actionNeededClaims.length}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Awaiting your response
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Decided / Settled</CardDescription>
                <CheckCircle2 className="size-4 text-emerald-600" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {decidedOrSettledCount}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  {approvedCount} approved · {settledCount} settled ·{' '}
                  {rejectedCount} rejected
                </p>
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <CardTitle>Recent Claims</CardTitle>
                <CardDescription>
                  Your most recently submitted claims.
                </CardDescription>
              </div>
              {totalClaims > 0 ? (
                <Link
                  to="/claimant/claims"
                  className={buttonVariants({ variant: 'outline', size: 'sm' })}
                >
                  View all claims
                  <ArrowRight className="size-3.5" />
                </Link>
              ) : null}
            </CardHeader>

            <CardContent>
              {recentClaims.length === 0 ? (
                <EmptyState
                  icon={FileText}
                  title="No claims submitted yet"
                  description="When you report a motor or property incident, your claim will appear here so you can follow its progress."
                  action={
                    <Link
                      to="/claimant/claims/new"
                      className={buttonVariants({ size: 'default' })}
                    >
                      <FilePlus2 className="size-4" />
                      Submit your first claim
                    </Link>
                  }
                />
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Reference</TableHead>
                      <TableHead>Type</TableHead>
                      <TableHead>Market</TableHead>
                      <TableHead>Incident Date</TableHead>
                      <TableHead className="text-right">
                        Estimated Loss
                      </TableHead>
                      <TableHead>Status</TableHead>
                      <TableHead>Submitted</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {recentClaims.map((claim) => (
                      <TableRow key={claim.id}>
                        <TableCell className="font-medium">
                          <Link
                            to={`/claimant/claims/${claim.id}`}
                            className="text-foreground underline-offset-4 hover:underline"
                          >
                            {claim.claimReference}
                          </Link>
                        </TableCell>
                        <TableCell>
                          {formatClaimType(claim.claimType)}
                        </TableCell>
                        <TableCell>{claim.market}</TableCell>
                        <TableCell className="tabular-nums">
                          {formatDate(claim.incidentDate)}
                        </TableCell>
                        <TableCell className="text-right">
                          <Money
                            amount={claim.estimatedLoss}
                            currency={claim.currency}
                          />
                        </TableCell>
                        <TableCell>
                          <StatusBadge status={claim.status} />
                        </TableCell>
                        <TableCell className="text-muted-foreground tabular-nums">
                          {formatDate(claim.createdAt)}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>
        </>
      )}
    </div>
  )
}
