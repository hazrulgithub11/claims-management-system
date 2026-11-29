import { useState } from 'react'
import { Info, Landmark, RefreshCw, RotateCcw } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Money } from '@/components/Money'
import { PageHeader } from '@/components/PageHeader'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { useMarkets } from '@/features/claims/queries'
import { ALL_CLAIM_TYPES, formatClaimType } from '@/features/claims/types'
import type { ClaimType } from '@/features/claims/types'
import { useLiabilityExposure } from '@/features/management/queries'
import type { LiabilityGroupBy } from '@/features/management/types'
import { formatDateTime } from '@/lib/format'

const ALL_VALUE = 'ALL'

const GROUP_BY_OPTIONS: ReadonlyArray<{
  value: LiabilityGroupBy
  label: string
}> = [
  { value: 'none', label: 'No grouping' },
  { value: 'market', label: 'By Market' },
  { value: 'claimType', label: 'By Claim Type' },
]

function formatBreakdownGroup(
  group: string,
  groupBy: LiabilityGroupBy,
): string {
  if (groupBy === 'claimType' && (group === 'MOTOR' || group === 'PROPERTY')) {
    return formatClaimType(group)
  }
  return group
}

function LiabilitySkeleton() {
  return (
    <div className="space-y-6">
      <Card>
        <CardHeader>
          <Skeleton className="h-5 w-48" />
          <Skeleton className="h-4 w-80" />
        </CardHeader>
        <CardContent className="space-y-3">
          {Array.from({ length: 3 }).map((_, index) => (
            <Skeleton key={index} className="h-10 w-full" />
          ))}
        </CardContent>
      </Card>
    </div>
  )
}

export function ManagerLiabilityPage() {
  const [groupBy, setGroupBy] = useState<LiabilityGroupBy>('none')
  const [marketFilter, setMarketFilter] = useState<string>(ALL_VALUE)
  const [claimTypeFilter, setClaimTypeFilter] = useState<
    ClaimType | typeof ALL_VALUE
  >(ALL_VALUE)

  const marketsQuery = useMarkets()
  const liabilityQuery = useLiabilityExposure({
    groupBy,
    market: marketFilter === ALL_VALUE ? undefined : marketFilter,
    claimType: claimTypeFilter === ALL_VALUE ? undefined : claimTypeFilter,
  })

  const hasActiveFilters =
    groupBy !== 'none' ||
    marketFilter !== ALL_VALUE ||
    claimTypeFilter !== ALL_VALUE

  const resetFilters = () => {
    setGroupBy('none')
    setMarketFilter(ALL_VALUE)
    setClaimTypeFilter(ALL_VALUE)
  }

  const selectedGroupByLabel =
    GROUP_BY_OPTIONS.find((opt) => opt.value === groupBy)?.label ??
    'No grouping'
  const selectedMarketLabel =
    marketFilter === ALL_VALUE ? 'All markets' : marketFilter
  const selectedTypeLabel =
    claimTypeFilter === ALL_VALUE ? 'All types' : formatClaimType(claimTypeFilter)

  const totals = liabilityQuery.data?.totals ?? []
  const breakdown = liabilityQuery.data?.breakdown ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title="Liability Exposure"
        description="Real-time financial exposure separated by currency, distinguishing claimant loss estimates from approved settlement amounts."
        actions={
          <Button
            variant="outline"
            size="sm"
            disabled={liabilityQuery.isFetching}
            onClick={() => {
              void liabilityQuery.refetch()
            }}
          >
            <RefreshCw
              className={
                liabilityQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'
              }
            />
            Refresh
          </Button>
        }
      />

      {/* Filter bar */}
      <Card>
        <CardContent className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2.5">
            <div className="flex flex-wrap items-center gap-2.5">
              <Select
                value={groupBy}
                onValueChange={(value) => {
                  if (value) {
                    setGroupBy(value as LiabilityGroupBy)
                  }
                }}
              >
                <SelectTrigger className="w-44" aria-label="Group breakdown by">
                  <SelectValue>{selectedGroupByLabel}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {GROUP_BY_OPTIONS.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>

              <Select
                value={marketFilter}
                onValueChange={(value) => {
                  if (value) {
                    setMarketFilter(value)
                  }
                }}
              >
                <SelectTrigger className="w-40" aria-label="Filter by market">
                  <SelectValue>{selectedMarketLabel}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={ALL_VALUE}>All markets</SelectItem>
                  {(marketsQuery.data ?? []).map((market) => (
                    <SelectItem key={market.code} value={market.code}>
                      {market.code} ({market.currency})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>

              <Select
                value={claimTypeFilter}
                onValueChange={(value) => {
                  if (value) {
                    setClaimTypeFilter(value as ClaimType | typeof ALL_VALUE)
                  }
                }}
              >
                <SelectTrigger className="w-36" aria-label="Filter by claim type">
                  <SelectValue>{selectedTypeLabel}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={ALL_VALUE}>All types</SelectItem>
                  {ALL_CLAIM_TYPES.map((claimType) => (
                    <SelectItem key={claimType} value={claimType}>
                      {formatClaimType(claimType)}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>

              {hasActiveFilters ? (
                <Button variant="ghost" size="sm" onClick={resetFilters}>
                  <RotateCcw className="size-3.5" />
                  Reset
                </Button>
              ) : null}
            </div>

            {liabilityQuery.data ? (
              <span className="text-xs text-muted-foreground tabular-nums">
                Last updated: {formatDateTime(liabilityQuery.data.generatedAt)}
              </span>
            ) : null}
          </div>

          <div className="flex items-start gap-2 rounded-lg border bg-muted/30 px-3 py-2.5 text-xs text-muted-foreground">
            <Info className="mt-0.5 size-3.5 shrink-0" />
            <p>
              Amounts are always reported{' '}
              <span className="font-medium text-foreground">per currency</span>{' '}
              without FX conversion.{' '}
              <span className="font-medium text-foreground">
                Open Estimated Loss
              </span>{' '}
              sums claimant estimates on undecided claims;{' '}
              <span className="font-medium text-foreground">
                Approved (Not Settled)
              </span>{' '}
              sums approved settlements awaiting payout;{' '}
              <span className="font-medium text-foreground">
                Total Outstanding
              </span>{' '}
              is their sum. Rejected and withdrawn claims are excluded.
            </p>
          </div>
        </CardContent>
      </Card>

      {liabilityQuery.isPending ? (
        <LiabilitySkeleton />
      ) : liabilityQuery.isError || !liabilityQuery.data ? (
        <ErrorState
          error={liabilityQuery.error}
          onRetry={() => {
            void liabilityQuery.refetch()
          }}
        />
      ) : (
        <>
          {/* Per-Currency Totals */}
          <Card>
            <CardHeader>
              <CardTitle>Totals by Currency</CardTitle>
              <CardDescription>
                Estimated loss vs. approved and settled payouts, strictly
                separated by currency.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {totals.length === 0 ? (
                <EmptyState
                  icon={Landmark}
                  title="No liability exposure data"
                  description={
                    hasActiveFilters
                      ? 'No non-rejected claims match your active filters.'
                      : 'Active, approved, and settled claim amounts will be summarized here by currency.'
                  }
                  action={
                    hasActiveFilters ? (
                      <Button variant="outline" size="sm" onClick={resetFilters}>
                        <RotateCcw className="size-3.5" />
                        Reset filters
                      </Button>
                    ) : undefined
                  }
                />
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Currency</TableHead>
                      <TableHead className="text-right">
                        Open Estimated Loss
                      </TableHead>
                      <TableHead className="text-right">
                        Approved (Not Settled)
                      </TableHead>
                      <TableHead className="text-right">
                        Total Outstanding
                      </TableHead>
                      <TableHead className="text-right">
                        Total Approved Settlement
                      </TableHead>
                      <TableHead className="text-right">
                        Total Settled (Paid)
                      </TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {totals.map((row) => (
                      <TableRow key={row.currency}>
                        <TableCell className="font-semibold">
                          {row.currency}
                        </TableCell>
                        <TableCell className="text-right">
                          <div className="flex flex-col items-end">
                            <Money
                              amount={row.openEstimatedExposure}
                              currency={row.currency}
                            />
                            <span className="text-[11px] text-muted-foreground tabular-nums">
                              {row.openClaimCount}{' '}
                              {row.openClaimCount === 1 ? 'claim' : 'claims'}
                            </span>
                          </div>
                        </TableCell>
                        <TableCell className="text-right">
                          <div className="flex flex-col items-end">
                            <Money
                              amount={row.approvedNotSettled}
                              currency={row.currency}
                            />
                            <span className="text-[11px] text-muted-foreground tabular-nums">
                              {row.approvedNotSettledCount}{' '}
                              {row.approvedNotSettledCount === 1
                                ? 'claim'
                                : 'claims'}
                            </span>
                          </div>
                        </TableCell>
                        <TableCell className="text-right font-semibold">
                          <Money
                            amount={row.outstandingExposure}
                            currency={row.currency}
                          />
                        </TableCell>
                        <TableCell className="text-right text-muted-foreground">
                          <Money
                            amount={row.totalApprovedSettlement}
                            currency={row.currency}
                          />
                        </TableCell>
                        <TableCell className="text-right text-muted-foreground">
                          <Money
                            amount={row.totalSettled}
                            currency={row.currency}
                          />
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>

          {/* Breakdown Table (only when grouped) */}
          {groupBy !== 'none' ? (
            <Card>
              <CardHeader>
                <CardTitle>
                  {groupBy === 'market'
                    ? 'Exposure Breakdown by Market'
                    : 'Exposure Breakdown by Claim Type'}
                </CardTitle>
                <CardDescription>
                  Per-currency figures broken down by{' '}
                  {groupBy === 'market' ? 'market' : 'claim type'}.
                </CardDescription>
              </CardHeader>
              <CardContent>
                {breakdown.length === 0 ? (
                  <EmptyState
                    icon={Landmark}
                    title="No breakdown rows available"
                    description="No claims matched the selected grouping and filters."
                    className="py-8"
                  />
                ) : (
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>
                          {groupBy === 'market' ? 'Market' : 'Claim Type'}
                        </TableHead>
                        <TableHead>Currency</TableHead>
                        <TableHead className="text-right">
                          Open Estimated Loss
                        </TableHead>
                        <TableHead className="text-right">
                          Approved (Not Settled)
                        </TableHead>
                        <TableHead className="text-right">
                          Total Outstanding
                        </TableHead>
                        <TableHead className="text-right">
                          Total Approved Settlement
                        </TableHead>
                        <TableHead className="text-right">
                          Total Settled (Paid)
                        </TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {breakdown.map((row) => (
                        <TableRow key={`${row.group}-${row.currency}`}>
                          <TableCell className="font-medium">
                            {formatBreakdownGroup(row.group, groupBy)}
                          </TableCell>
                          <TableCell>{row.currency}</TableCell>
                          <TableCell className="text-right">
                            <Money
                              amount={row.openEstimatedExposure}
                              currency={row.currency}
                            />
                          </TableCell>
                          <TableCell className="text-right">
                            <Money
                              amount={row.approvedNotSettled}
                              currency={row.currency}
                            />
                          </TableCell>
                          <TableCell className="text-right font-semibold">
                            <Money
                              amount={row.outstandingExposure}
                              currency={row.currency}
                            />
                          </TableCell>
                          <TableCell className="text-right text-muted-foreground">
                            <Money
                              amount={row.totalApprovedSettlement}
                              currency={row.currency}
                            />
                          </TableCell>
                          <TableCell className="text-right text-muted-foreground">
                            <Money
                              amount={row.totalSettled}
                              currency={row.currency}
                            />
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                )}
              </CardContent>
            </Card>
          ) : null}
        </>
      )}
    </div>
  )
}
