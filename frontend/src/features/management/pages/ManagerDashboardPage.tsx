import { Link } from 'react-router'
import {
  ArrowRight,
  Car,
  CheckCircle2,
  Clock,
  FileText,
  Home,
  Hourglass,
  Inbox,
  Landmark,
  MessageSquareMore,
  RefreshCw,
} from 'lucide-react'
import { ALL_CLAIM_STATUSES } from '@/components/claimStatus'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Money } from '@/components/Money'
import { PageHeader } from '@/components/PageHeader'
import { StatusBadge } from '@/components/StatusBadge'
import { Button, buttonVariants } from '@/components/ui/button'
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
import { formatDurationBetween } from '@/features/management/formatters'
import { useDashboard } from '@/features/management/queries'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

function DashboardSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        {Array.from({ length: 5 }).map((_, index) => (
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
      <div className="grid gap-6 lg:grid-cols-2">
        <Skeleton className="h-72 w-full rounded-xl" />
        <Skeleton className="h-72 w-full rounded-xl" />
      </div>
      <Skeleton className="h-48 w-full rounded-xl" />
    </div>
  )
}

export function ManagerDashboardPage() {
  const dashboardQuery = useDashboard()

  return (
    <div className="space-y-6">
      <PageHeader
        title="Management Dashboard"
        description="Real-time operational overview of claim volumes, queue ageing, and per-currency outstanding exposure."
        actions={
          <>
            <Button
              variant="outline"
              size="sm"
              disabled={dashboardQuery.isFetching}
              onClick={() => {
                void dashboardQuery.refetch()
              }}
            >
              <RefreshCw
                className={
                  dashboardQuery.isFetching
                    ? 'size-3.5 animate-spin'
                    : 'size-3.5'
                }
              />
              Refresh
            </Button>
            <Link
              to="/manager/claims"
              className={buttonVariants({ size: 'sm' })}
            >
              <FileText className="size-4" />
              All Claims
            </Link>
          </>
        }
      />

      {dashboardQuery.isPending ? (
        <DashboardSkeleton />
      ) : dashboardQuery.isError || !dashboardQuery.data ? (
        <ErrorState
          error={dashboardQuery.error}
          onRetry={() => {
            void dashboardQuery.refetch()
          }}
        />
      ) : (
        (() => {
          const data = dashboardQuery.data
          const pendingCount = data.countsByStatus.PENDING_ASSIGNMENT ?? 0
          const underReviewCount = data.countsByStatus.UNDER_REVIEW ?? 0
          const infoRequestedCount =
            data.countsByStatus.INFORMATION_REQUESTED ?? 0
          const approvedNotSettledCount = data.countsByStatus.APPROVED ?? 0
          const motorCount = data.countsByType.MOTOR ?? 0
          const propertyCount = data.countsByType.PROPERTY ?? 0
          const totalAllClaims = ALL_CLAIM_STATUSES.reduce(
            (sum, status) => sum + (data.countsByStatus[status] ?? 0),
            0,
          )

          return (
            <>
              <p className="text-xs text-muted-foreground tabular-nums">
                Last updated: {formatDateTime(data.generatedAt)} · Refreshes
                automatically every 30s
              </p>

              {/* Top KPI Cards */}
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
                <Card>
                  <CardHeader className="flex flex-row items-center justify-between pb-1">
                    <CardDescription>Open Claims</CardDescription>
                    <FileText className="size-4 text-muted-foreground" />
                  </CardHeader>
                  <CardContent>
                    <p className="text-2xl font-semibold tabular-nums">
                      {data.openClaims}
                    </p>
                    <p className="mt-1 text-xs text-muted-foreground tabular-nums">
                      Of {totalAllClaims} total claims
                    </p>
                  </CardContent>
                </Card>

                <Link
                  to="/manager/claims?status=PENDING_ASSIGNMENT"
                  className="group block"
                >
                  <Card
                    className={cn(
                      'h-full transition-colors group-hover:border-foreground/25',
                      pendingCount > 0
                        ? 'border-amber-200 ring-amber-200/70'
                        : '',
                    )}
                  >
                    <CardHeader className="flex flex-row items-center justify-between pb-1">
                      <CardDescription>Pending Assignment</CardDescription>
                      <Inbox
                        className={cn(
                          'size-4',
                          pendingCount > 0
                            ? 'text-amber-600'
                            : 'text-muted-foreground',
                        )}
                      />
                    </CardHeader>
                    <CardContent>
                      <p className="text-2xl font-semibold tabular-nums">
                        {pendingCount}
                      </p>
                      <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground group-hover:text-foreground">
                        In shared queue
                        <ArrowRight className="size-3" />
                      </p>
                    </CardContent>
                  </Card>
                </Link>

                <Link
                  to="/manager/claims?status=UNDER_REVIEW"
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
                  to="/manager/claims?status=INFORMATION_REQUESTED"
                  className="group block"
                >
                  <Card className="h-full transition-colors group-hover:border-foreground/25">
                    <CardHeader className="flex flex-row items-center justify-between pb-1">
                      <CardDescription>Info Requested</CardDescription>
                      <MessageSquareMore className="size-4 text-orange-600" />
                    </CardHeader>
                    <CardContent>
                      <p className="text-2xl font-semibold tabular-nums">
                        {infoRequestedCount}
                      </p>
                      <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground group-hover:text-foreground">
                        Awaiting claimant
                        <ArrowRight className="size-3" />
                      </p>
                    </CardContent>
                  </Card>
                </Link>

                <Link
                  to="/manager/claims?status=APPROVED"
                  className="group block"
                >
                  <Card className="h-full transition-colors group-hover:border-foreground/25">
                    <CardHeader className="flex flex-row items-center justify-between pb-1">
                      <CardDescription>Approved (Not Settled)</CardDescription>
                      <CheckCircle2 className="size-4 text-emerald-600" />
                    </CardHeader>
                    <CardContent>
                      <p className="text-2xl font-semibold tabular-nums">
                        {approvedNotSettledCount}
                      </p>
                      <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground group-hover:text-foreground">
                        Awaiting settlement
                        <ArrowRight className="size-3" />
                      </p>
                    </CardContent>
                  </Card>
                </Link>
              </div>

              {/* Status Breakdown & Queue Ageing / Claim Type Mix */}
              <div className="grid gap-6 lg:grid-cols-2">
                <Card>
                  <CardHeader>
                    <CardTitle>Claims by Status</CardTitle>
                    <CardDescription>
                      Select any status to view matching claims in All Claims.
                    </CardDescription>
                  </CardHeader>
                  <CardContent>
                    <div className="divide-y rounded-lg border">
                      {ALL_CLAIM_STATUSES.map((status) => {
                        const count = data.countsByStatus[status] ?? 0
                        return (
                          <Link
                            key={status}
                            to={`/manager/claims?status=${status}`}
                            className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-sm transition-colors hover:bg-muted/40"
                          >
                            <StatusBadge status={status} />
                            <div className="flex items-center gap-2">
                              <span className="font-semibold text-foreground tabular-nums">
                                {count}
                              </span>
                              <ArrowRight className="size-3.5 text-muted-foreground" />
                            </div>
                          </Link>
                        )
                      })}
                    </div>
                  </CardContent>
                </Card>

                <div className="space-y-6">
                  <Card>
                    <CardHeader>
                      <CardTitle>Queue Ageing</CardTitle>
                      <CardDescription>
                        Age of the oldest unassigned claim currently waiting in
                        the shared queue.
                      </CardDescription>
                    </CardHeader>
                    <CardContent>
                      {data.oldestPendingSubmittedAt ? (
                        <div className="flex items-start justify-between gap-4 rounded-lg border border-amber-200/80 bg-amber-50/50 p-4">
                          <div className="space-y-1">
                            <p className="text-xs font-medium text-amber-900">
                              Oldest Pending Claim
                            </p>
                            <p className="text-2xl font-semibold text-foreground tabular-nums">
                              {formatDurationBetween(
                                data.oldestPendingSubmittedAt,
                                data.generatedAt,
                              )}
                            </p>
                            <p className="text-xs text-muted-foreground tabular-nums">
                              Submitted{' '}
                              {formatDateTime(data.oldestPendingSubmittedAt)}
                            </p>
                          </div>
                          <Hourglass className="size-5 shrink-0 text-amber-600" />
                        </div>
                      ) : (
                        <div className="rounded-lg border bg-muted/20 p-4 text-sm text-muted-foreground">
                          No claims are currently pending assignment.
                        </div>
                      )}
                    </CardContent>
                  </Card>

                  <Card>
                    <CardHeader>
                      <CardTitle>Claims by Type</CardTitle>
                      <CardDescription>
                        All-time breakdown across motor and property claims.
                      </CardDescription>
                    </CardHeader>
                    <CardContent className="grid gap-3 sm:grid-cols-2">
                      <Link
                        to="/manager/claims?type=MOTOR"
                        className="group flex items-center justify-between rounded-lg border p-3.5 transition-colors hover:border-foreground/25 hover:bg-muted/30"
                      >
                        <div className="flex items-center gap-3">
                          <div className="flex size-9 items-center justify-center rounded-md border bg-muted/40 text-muted-foreground">
                            <Car className="size-4" />
                          </div>
                          <div>
                            <p className="text-xs text-muted-foreground">
                              Motor
                            </p>
                            <p className="text-xl font-semibold tabular-nums">
                              {motorCount}
                            </p>
                          </div>
                        </div>
                        <ArrowRight className="size-4 text-muted-foreground transition-transform group-hover:translate-x-0.5" />
                      </Link>

                      <Link
                        to="/manager/claims?type=PROPERTY"
                        className="group flex items-center justify-between rounded-lg border p-3.5 transition-colors hover:border-foreground/25 hover:bg-muted/30"
                      >
                        <div className="flex items-center gap-3">
                          <div className="flex size-9 items-center justify-center rounded-md border bg-muted/40 text-muted-foreground">
                            <Home className="size-4" />
                          </div>
                          <div>
                            <p className="text-xs text-muted-foreground">
                              Property
                            </p>
                            <p className="text-xl font-semibold tabular-nums">
                              {propertyCount}
                            </p>
                          </div>
                        </div>
                        <ArrowRight className="size-4 text-muted-foreground transition-transform group-hover:translate-x-0.5" />
                      </Link>
                    </CardContent>
                  </Card>
                </div>
              </div>

              {/* Per-Currency Outstanding Liability Summary */}
              <Card>
                <CardHeader className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <CardTitle>
                      Outstanding Liability Summary (Per Currency)
                    </CardTitle>
                    <CardDescription>
                      Open estimated loss plus approved unsettled settlements.
                      Reported strictly per currency with no FX conversion.
                    </CardDescription>
                  </div>
                  <Link
                    to="/manager/liability"
                    className={buttonVariants({
                      variant: 'outline',
                      size: 'sm',
                    })}
                  >
                    <Landmark className="size-3.5" />
                    Full Liability Report
                    <ArrowRight className="size-3.5" />
                  </Link>
                </CardHeader>
                <CardContent>
                  {data.liabilitySummary.length === 0 ? (
                    <EmptyState
                      icon={Landmark}
                      title="No outstanding liability exposure"
                      description="There are currently no open or approved-unsettled claims contributing to exposure."
                      className="py-8"
                    />
                  ) : (
                    <Table>
                      <TableHeader>
                        <TableRow>
                          <TableHead>Currency</TableHead>
                          <TableHead className="text-right">
                            Outstanding Exposure
                          </TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {data.liabilitySummary.map((item) => (
                          <TableRow key={item.currency}>
                            <TableCell className="font-medium">
                              {item.currency}
                            </TableCell>
                            <TableCell className="text-right font-semibold">
                              <Money
                                amount={item.outstandingExposure}
                                currency={item.currency}
                              />
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </CardContent>
              </Card>
            </>
          )
        })()
      )}
    </div>
  )
}
