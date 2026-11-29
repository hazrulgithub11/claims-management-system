import { Briefcase, Inbox, RefreshCw, Users } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Button } from '@/components/ui/button'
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
  TableFooter,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { useWorkload } from '@/features/management/queries'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

function WorkloadSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-3">
        {Array.from({ length: 3 }).map((_, index) => (
          <Card key={index}>
            <CardHeader className="pb-2">
              <Skeleton className="h-4 w-32" />
            </CardHeader>
            <CardContent className="space-y-2">
              <Skeleton className="h-7 w-14" />
              <Skeleton className="h-3 w-36" />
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

export function TeamWorkloadView() {
  const workloadQuery = useWorkload()

  if (workloadQuery.isPending) {
    return <WorkloadSkeleton />
  }

  if (workloadQuery.isError || !workloadQuery.data) {
    return (
      <ErrorState
        error={workloadQuery.error}
        onRetry={() => {
          void workloadQuery.refetch()
        }}
      />
    )
  }

  const data = workloadQuery.data
  const officers = data.officers

  const totalUnderReview = officers.reduce(
    (sum, item) => sum + item.underReview,
    0,
  )
  const totalInfoRequested = officers.reduce(
    (sum, item) => sum + item.informationRequested,
    0,
  )
  const totalApprovedNotSettled = officers.reduce(
    (sum, item) => sum + item.approvedAwaitingSettlement,
    0,
  )
  const totalActiveClaims = officers.reduce(
    (sum, item) => sum + item.totalActive,
    0,
  )

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
        <span className="tabular-nums">
          Last updated: {formatDateTime(data.generatedAt)}
        </span>
        <Button
          variant="outline"
          size="xs"
          disabled={workloadQuery.isFetching}
          onClick={() => {
            void workloadQuery.refetch()
          }}
        >
          <RefreshCw
            className={
              workloadQuery.isFetching ? 'size-3 animate-spin' : 'size-3'
            }
          />
          Refresh
        </Button>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        <Card
          className={cn(
            data.pendingAssignment > 0
              ? 'border-amber-200 ring-amber-200/70'
              : '',
          )}
        >
          <CardHeader className="flex flex-row items-center justify-between pb-1">
            <CardDescription>Pending Assignment Queue</CardDescription>
            <Inbox
              className={cn(
                'size-4',
                data.pendingAssignment > 0
                  ? 'text-amber-600'
                  : 'text-muted-foreground',
              )}
            />
          </CardHeader>
          <CardContent>
            <p className="text-2xl font-semibold tabular-nums">
              {data.pendingAssignment}
            </p>
            <p className="mt-1 text-xs text-muted-foreground">
              Unassigned claims waiting for officer pickup
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex flex-row items-center justify-between pb-1">
            <CardDescription>Total Assigned Active</CardDescription>
            <Briefcase className="size-4 text-sky-600" />
          </CardHeader>
          <CardContent>
            <p className="text-2xl font-semibold tabular-nums">
              {totalActiveClaims}
            </p>
            <p className="mt-1 text-xs text-muted-foreground">
              Under review, info requested, or awaiting settlement
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex flex-row items-center justify-between pb-1">
            <CardDescription>Active Officers</CardDescription>
            <Users className="size-4 text-muted-foreground" />
          </CardHeader>
          <CardContent>
            <p className="text-2xl font-semibold tabular-nums">
              {officers.length}
            </p>
            <p className="mt-1 text-xs text-muted-foreground">
              Includes officers with zero active claims
            </p>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Active Claims by Officer</CardTitle>
          <CardDescription>
            Current active caseload distribution across active claims officers.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {officers.length === 0 ? (
            <EmptyState
              icon={Users}
              title="No active officers found"
              description="Active claims officers will appear here once accounts are enabled."
            />
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Officer</TableHead>
                  <TableHead className="text-right">Under Review</TableHead>
                  <TableHead className="text-right">Info Requested</TableHead>
                  <TableHead className="text-right">
                    Approved (Not Settled)
                  </TableHead>
                  <TableHead className="text-right">Total Active</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {officers.map((officer) => (
                  <TableRow key={officer.officerId}>
                    <TableCell className="font-medium">
                      {officer.officerName}
                    </TableCell>
                    <TableCell className="text-right tabular-nums">
                      {officer.underReview}
                    </TableCell>
                    <TableCell className="text-right tabular-nums">
                      {officer.informationRequested}
                    </TableCell>
                    <TableCell className="text-right tabular-nums">
                      {officer.approvedAwaitingSettlement}
                    </TableCell>
                    <TableCell className="text-right font-semibold tabular-nums">
                      {officer.totalActive}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
              <TableFooter>
                <TableRow>
                  <TableCell className="font-semibold">Team Total</TableCell>
                  <TableCell className="text-right font-semibold tabular-nums">
                    {totalUnderReview}
                  </TableCell>
                  <TableCell className="text-right font-semibold tabular-nums">
                    {totalInfoRequested}
                  </TableCell>
                  <TableCell className="text-right font-semibold tabular-nums">
                    {totalApprovedNotSettled}
                  </TableCell>
                  <TableCell className="text-right font-semibold tabular-nums">
                    {totalActiveClaims}
                  </TableCell>
                </TableRow>
              </TableFooter>
            </Table>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
