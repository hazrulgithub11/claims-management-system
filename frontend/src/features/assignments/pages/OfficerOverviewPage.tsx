import { Link } from 'react-router'
import {
  ArrowRight,
  Briefcase,
  CheckCircle2,
  Clock,
  Inbox,
  MessageSquareMore,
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
import { useQueue } from '@/features/assignments/queries'
import { useAuth } from '@/features/auth/authContext'
import { useClaims } from '@/features/claims/queries'
import { formatClaimType } from '@/features/claims/types'
import { formatDate } from '@/lib/format'
import { cn } from '@/lib/utils'

function OverviewSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {Array.from({ length: 4 }).map((_, index) => (
          <Card key={index}>
            <CardHeader className="pb-2">
              <Skeleton className="h-4 w-28" />
            </CardHeader>
            <CardContent className="space-y-2">
              <Skeleton className="h-7 w-12" />
              <Skeleton className="h-3 w-32" />
            </CardContent>
          </Card>
        ))}
      </div>
      <Card>
        <CardHeader>
          <Skeleton className="h-5 w-44" />
          <Skeleton className="h-4 w-64" />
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

export function OfficerOverviewPage() {
  const { user } = useAuth()
  const claimsQuery = useClaims(
    { scope: 'assigned', page: 0, size: 100, sort: 'updatedAt,desc' },
    { refetchInterval: 30_000 },
  )
  const queueQuery = useQueue(
    { page: 0, size: 1 },
    { refetchInterval: 20_000 },
  )

  const claims = claimsQuery.data?.content ?? []
  const totalAssigned = claimsQuery.data?.totalElements ?? 0
  const queueCount = queueQuery.data?.totalElements ?? 0

  const underReviewCount = claims.filter(
    (claim) => claim.status === 'UNDER_REVIEW',
  ).length
  const awaitingInfoCount = claims.filter(
    (claim) => claim.status === 'INFORMATION_REQUESTED',
  ).length
  const approvedReadyCount = claims.filter(
    (claim) => claim.status === 'APPROVED',
  ).length
  const settledCount = claims.filter(
    (claim) => claim.status === 'SETTLED',
  ).length
  const rejectedCount = claims.filter(
    (claim) => claim.status === 'REJECTED',
  ).length

  const recentClaims = claims.slice(0, 6)

  const isInitialLoading = claimsQuery.isPending || queueQuery.isPending

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Officer Overview${user?.name ? ` · ${user.name.split(' ')[0]}` : ''}`}
        description="Monitor the shared intake queue and manage claims assigned to you."
        actions={
          <>
            <Link
              to="/officer/claims"
              className={buttonVariants({ variant: 'outline', size: 'default' })}
            >
              <Briefcase className="size-4" />
              My Claims
            </Link>
            <Link
              to="/officer/queue"
              className={buttonVariants({ size: 'default' })}
            >
              <Inbox className="size-4" />
              Shared Queue
            </Link>
          </>
        }
      />

      {isInitialLoading ? (
        <OverviewSkeleton />
      ) : claimsQuery.isError ? (
        <ErrorState
          error={claimsQuery.error}
          onRetry={() => {
            void claimsQuery.refetch()
            void queueQuery.refetch()
          }}
        />
      ) : (
        <>
          {queueQuery.isError ? (
            <ErrorState
              error={queueQuery.error}
              title="Unable to load shared queue count"
              onRetry={() => {
                void queueQuery.refetch()
              }}
            />
          ) : null}

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Link to="/officer/queue" className="group block">
              <Card
                className={cn(
                  'h-full transition-colors group-hover:border-foreground/25',
                  queueCount > 0 ? 'border-amber-200 ring-amber-200/70' : '',
                )}
              >
                <CardHeader className="flex flex-row items-center justify-between pb-1">
                  <CardDescription>Shared Queue</CardDescription>
                  <Inbox
                    className={cn(
                      'size-4',
                      queueCount > 0
                        ? 'text-amber-600'
                        : 'text-muted-foreground',
                    )}
                  />
                </CardHeader>
                <CardContent>
                  <p className="text-2xl font-semibold tabular-nums">
                    {queueQuery.isError ? '—' : queueCount}
                  </p>
                  <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground group-hover:text-foreground">
                    Pending pickup (FIFO)
                    <ArrowRight className="size-3" />
                  </p>
                </CardContent>
              </Card>
            </Link>

            <Link
              to="/officer/claims?status=UNDER_REVIEW"
              className="group block"
            >
              <Card className="h-full transition-colors group-hover:border-foreground/25">
                <CardHeader className="flex flex-row items-center justify-between pb-1">
                  <CardDescription>Under Review</CardDescription>
                  <Clock className="size-4 text-sky-600" />
                </CardHeader>
                <CardContent>
                  <p className="text-2xl font-semibold tabular-nums">
                    {underReviewCount}
                  </p>
                  <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground group-hover:text-foreground">
                    Active assessment
                    <ArrowRight className="size-3" />
                  </p>
                </CardContent>
              </Card>
            </Link>

            <Link
              to="/officer/claims?status=INFORMATION_REQUESTED"
              className="group block"
            >
              <Card className="h-full transition-colors group-hover:border-foreground/25">
                <CardHeader className="flex flex-row items-center justify-between pb-1">
                  <CardDescription>Awaiting Information</CardDescription>
                  <MessageSquareMore className="size-4 text-orange-600" />
                </CardHeader>
                <CardContent>
                  <p className="text-2xl font-semibold tabular-nums">
                    {awaitingInfoCount}
                  </p>
                  <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground group-hover:text-foreground">
                    Waiting for claimant reply
                    <ArrowRight className="size-3" />
                  </p>
                </CardContent>
              </Card>
            </Link>

            <Link to="/officer/claims?status=APPROVED" className="group block">
              <Card
                className={cn(
                  'h-full transition-colors group-hover:border-foreground/25',
                  approvedReadyCount > 0
                    ? 'border-emerald-200 ring-emerald-200/70'
                    : '',
                )}
              >
                <CardHeader className="flex flex-row items-center justify-between pb-1">
                  <CardDescription>Approved — Ready to Settle</CardDescription>
                  <CheckCircle2 className="size-4 text-emerald-600" />
                </CardHeader>
                <CardContent>
                  <p className="text-2xl font-semibold tabular-nums">
                    {approvedReadyCount}
                  </p>
                  <p className="mt-1 text-xs text-muted-foreground">
                    {settledCount} settled · {rejectedCount} rejected
                  </p>
                </CardContent>
              </Card>
            </Link>
          </div>

          <Card>
            <CardHeader className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <CardTitle>Recent Assigned Claims</CardTitle>
                <CardDescription>
                  Your most recently updated claims ({totalAssigned} total
                  assigned).
                </CardDescription>
              </div>
              {totalAssigned > 0 ? (
                <Link
                  to="/officer/claims"
                  className={buttonVariants({ variant: 'outline', size: 'sm' })}
                >
                  View all my claims
                  <ArrowRight className="size-3.5" />
                </Link>
              ) : null}
            </CardHeader>

            <CardContent>
              {recentClaims.length === 0 ? (
                <EmptyState
                  icon={Briefcase}
                  title="No claims assigned to you yet"
                  description="Pick up the oldest unassigned claim from the shared queue to begin assessment."
                  action={
                    <Link
                      to="/officer/queue"
                      className={buttonVariants({ size: 'default' })}
                    >
                      <Inbox className="size-4" />
                      Go to Shared Queue
                    </Link>
                  }
                />
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Reference</TableHead>
                      <TableHead>Claimant</TableHead>
                      <TableHead>Type</TableHead>
                      <TableHead>Market</TableHead>
                      <TableHead className="text-right">
                        Estimated Loss
                      </TableHead>
                      <TableHead>Status</TableHead>
                      <TableHead>Updated</TableHead>
                      <TableHead className="text-right">Action</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {recentClaims.map((claim) => (
                      <TableRow key={claim.id}>
                        <TableCell className="font-medium">
                          <Link
                            to={`/officer/claims/${claim.id}`}
                            className="text-foreground underline-offset-4 hover:underline"
                          >
                            {claim.claimReference}
                          </Link>
                        </TableCell>
                        <TableCell>{claim.claimantName ?? '—'}</TableCell>
                        <TableCell>
                          {formatClaimType(claim.claimType)}
                        </TableCell>
                        <TableCell>{claim.market}</TableCell>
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
                          {formatDate(claim.updatedAt)}
                        </TableCell>
                        <TableCell className="text-right">
                          <Link
                            to={`/officer/claims/${claim.id}`}
                            className={buttonVariants({
                              variant: 'ghost',
                              size: 'xs',
                            })}
                          >
                            Open
                          </Link>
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
