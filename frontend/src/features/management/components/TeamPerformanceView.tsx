import { useId, useState } from 'react'
import {
  BarChart3,
  CheckCircle2,
  Clock,
  FileCheck,
  RefreshCw,
  RotateCcw,
  Timer,
} from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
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
import {
  formatHours,
  formatRoleLabel,
} from '@/features/management/formatters'
import { usePerformance } from '@/features/management/queries'
import type { PerformanceQueryParams } from '@/features/management/types'
import { formatDateTime } from '@/lib/format'

function PerformanceSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {Array.from({ length: 4 }).map((_, index) => (
          <Card key={index}>
            <CardHeader className="pb-2">
              <Skeleton className="h-4 w-28" />
            </CardHeader>
            <CardContent className="space-y-2">
              <Skeleton className="h-7 w-16" />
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

export function TeamPerformanceView() {
  const fromId = useId()
  const toId = useId()

  const [fromInput, setFromInput] = useState('')
  const [toInput, setToInput] = useState('')
  const [appliedRange, setAppliedRange] = useState<PerformanceQueryParams>({})
  const [rangeError, setRangeError] = useState<string | null>(null)

  const performanceQuery = usePerformance(appliedRange)

  const handleApplyRange = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (fromInput && toInput && fromInput > toInput) {
      setRangeError('Start date ("From") must be on or before end date ("To").')
      return
    }
    setRangeError(null)
    setAppliedRange({
      from: fromInput || undefined,
      to: toInput || undefined,
    })
  }

  const handleClearRange = () => {
    setFromInput('')
    setToInput('')
    setRangeError(null)
    setAppliedRange({})
  }

  const hasAppliedRange = Boolean(appliedRange.from || appliedRange.to)
  const hasDraftInput = Boolean(fromInput || toInput)

  const periodDescription =
    appliedRange.from && appliedRange.to
      ? `${appliedRange.from} to ${appliedRange.to} (UTC, inclusive)`
      : appliedRange.from
        ? `From ${appliedRange.from} onwards (UTC)`
        : appliedRange.to
          ? `Up to ${appliedRange.to} (UTC)`
          : 'All time'

  return (
    <div className="space-y-6">
      {/* Date range filter bar */}
      <Card>
        <CardContent className="space-y-3">
          <form
            onSubmit={handleApplyRange}
            className="flex flex-wrap items-end justify-between gap-3"
          >
            <div className="flex flex-wrap items-end gap-3">
              <div className="space-y-1">
                <Label htmlFor={fromId} className="text-xs">
                  From (UTC date)
                </Label>
                <Input
                  id={fromId}
                  type="date"
                  value={fromInput}
                  onChange={(event) => {
                    setFromInput(event.target.value)
                    if (rangeError) {
                      setRangeError(null)
                    }
                  }}
                  className="w-40"
                />
              </div>

              <div className="space-y-1">
                <Label htmlFor={toId} className="text-xs">
                  To (UTC date)
                </Label>
                <Input
                  id={toId}
                  type="date"
                  value={toInput}
                  onChange={(event) => {
                    setToInput(event.target.value)
                    if (rangeError) {
                      setRangeError(null)
                    }
                  }}
                  className="w-40"
                />
              </div>

              <Button type="submit" size="sm">
                Apply range
              </Button>

              {hasAppliedRange || hasDraftInput ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  onClick={handleClearRange}
                >
                  <RotateCcw className="size-3.5" />
                  Clear
                </Button>
              ) : null}
            </div>

            <div className="flex items-center gap-2 text-xs text-muted-foreground">
              {performanceQuery.data ? (
                <span className="tabular-nums">
                  Last updated:{' '}
                  {formatDateTime(performanceQuery.data.generatedAt)}
                </span>
              ) : null}
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={performanceQuery.isFetching}
                onClick={() => {
                  void performanceQuery.refetch()
                }}
              >
                <RefreshCw
                  className={
                    performanceQuery.isFetching
                      ? 'size-3 animate-spin'
                      : 'size-3'
                  }
                />
                Refresh
              </Button>
            </div>
          </form>

          {rangeError ? (
            <p role="alert" className="text-xs text-destructive">
              {rangeError}
            </p>
          ) : (
            <p className="text-xs text-muted-foreground">
              Reporting period:{' '}
              <span className="font-medium text-foreground">
                {periodDescription}
              </span>
              . Decisions are attributed to the actual decision maker (officer
              or manager); averages show “—” when no decisions occurred in the
              period.
            </p>
          )}
        </CardContent>
      </Card>

      {performanceQuery.isPending ? (
        <PerformanceSkeleton />
      ) : performanceQuery.isError || !performanceQuery.data ? (
        <ErrorState
          error={performanceQuery.error}
          onRetry={() => {
            void performanceQuery.refetch()
          }}
        />
      ) : (
        <>
          {/* Team summary KPI cards */}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Decisions Recorded</CardDescription>
                <CheckCircle2 className="size-4 text-emerald-600" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {performanceQuery.data.team.processed}
                </p>
                <p className="mt-1 text-xs text-muted-foreground tabular-nums">
                  {performanceQuery.data.team.approvals} approved ·{' '}
                  {performanceQuery.data.team.rejections} rejected
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Claims Settled</CardDescription>
                <FileCheck className="size-4 text-teal-600" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {performanceQuery.data.team.settled}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Completed settlements in period
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Avg. Handling Time</CardDescription>
                <Clock className="size-4 text-sky-600" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {formatHours(performanceQuery.data.team.avgHandlingHours)}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  First assignment → decision
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-1">
                <CardDescription>Avg. Time to Decision</CardDescription>
                <Timer className="size-4 text-muted-foreground" />
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tabular-nums">
                  {formatHours(
                    performanceQuery.data.team.avgTimeToDecisionHours,
                  )}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Submission → decision
                </p>
              </CardContent>
            </Card>
          </div>

          {/* Per-person performance table */}
          <Card>
            <CardHeader>
              <CardTitle>Performance by Staff Member</CardTitle>
              <CardDescription>
                Individual decision counts, settlements, releases, and average
                turnaround times.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {performanceQuery.data.people.length === 0 ? (
                <EmptyState
                  icon={BarChart3}
                  title="No staff performance records"
                  description="Decision and handling metrics will appear here as staff process claims."
                />
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Staff Member</TableHead>
                      <TableHead>Role</TableHead>
                      <TableHead className="text-right">Processed</TableHead>
                      <TableHead className="text-right">Approved</TableHead>
                      <TableHead className="text-right">Rejected</TableHead>
                      <TableHead className="text-right">Settled</TableHead>
                      <TableHead className="text-right">Releases</TableHead>
                      <TableHead className="text-right">
                        Avg. Handling
                      </TableHead>
                      <TableHead className="text-right">
                        Avg. Time to Decision
                      </TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {performanceQuery.data.people.map((person) => (
                      <TableRow key={person.userId}>
                        <TableCell className="font-medium">
                          {person.name}
                        </TableCell>
                        <TableCell>
                          <Badge variant="outline" className="text-[11px]">
                            {formatRoleLabel(person.role)}
                          </Badge>
                        </TableCell>
                        <TableCell className="text-right font-medium tabular-nums">
                          {person.processed}
                        </TableCell>
                        <TableCell className="text-right tabular-nums">
                          {person.approvals}
                        </TableCell>
                        <TableCell className="text-right tabular-nums">
                          {person.rejections}
                        </TableCell>
                        <TableCell className="text-right tabular-nums">
                          {person.settled}
                        </TableCell>
                        <TableCell className="text-right tabular-nums">
                          {person.releases}
                        </TableCell>
                        <TableCell className="text-right text-muted-foreground tabular-nums">
                          {formatHours(person.avgHandlingHours)}
                        </TableCell>
                        <TableCell className="text-right text-muted-foreground tabular-nums">
                          {formatHours(person.avgTimeToDecisionHours)}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                  <TableFooter>
                    <TableRow>
                      <TableCell colSpan={2} className="font-semibold">
                        Team Totals / Averages
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {performanceQuery.data.team.processed}
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {performanceQuery.data.team.approvals}
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {performanceQuery.data.team.rejections}
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {performanceQuery.data.team.settled}
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {performanceQuery.data.people.reduce(
                          (sum, p) => sum + p.releases,
                          0,
                        )}
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {formatHours(
                          performanceQuery.data.team.avgHandlingHours,
                        )}
                      </TableCell>
                      <TableCell className="text-right font-semibold tabular-nums">
                        {formatHours(
                          performanceQuery.data.team.avgTimeToDecisionHours,
                        )}
                      </TableCell>
                    </TableRow>
                  </TableFooter>
                </Table>
              )}
            </CardContent>
          </Card>
        </>
      )}
    </div>
  )
}
