import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Briefcase, Inbox, RotateCcw } from 'lucide-react'
import type { ClaimStatus } from '@/components/claimStatus'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Money } from '@/components/Money'
import { PageHeader } from '@/components/PageHeader'
import { PaginationControls } from '@/components/PaginationControls'
import { StatusBadge } from '@/components/StatusBadge'
import { Button, buttonVariants } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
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
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { useClaims, useMarkets } from '@/features/claims/queries'
import { ALL_CLAIM_TYPES, formatClaimType } from '@/features/claims/types'
import type { ClaimType } from '@/features/claims/types'
import { formatDate } from '@/lib/format'

const ALL_VALUE = 'ALL'
const PAGE_SIZE = 15

const OFFICER_STATUS_TABS: ReadonlyArray<{
  value: ClaimStatus | typeof ALL_VALUE
  label: string
}> = [
  { value: ALL_VALUE, label: 'All' },
  { value: 'UNDER_REVIEW', label: 'Under Review' },
  { value: 'INFORMATION_REQUESTED', label: 'Info Requested' },
  { value: 'APPROVED', label: 'Approved' },
  { value: 'SETTLED', label: 'Settled' },
  { value: 'REJECTED', label: 'Rejected' },
]

const SORT_OPTIONS = [
  { value: 'updatedAt,desc', label: 'Recently updated' },
  { value: 'createdAt,asc', label: 'Oldest submitted' },
  { value: 'createdAt,desc', label: 'Newest submitted' },
  { value: 'incidentDate,desc', label: 'Latest incident date' },
  { value: 'estimatedLoss,desc', label: 'Highest estimated loss' },
] as const

function parseStatusTab(
  raw: string | null,
): ClaimStatus | typeof ALL_VALUE {
  if (!raw) {
    return ALL_VALUE
  }
  const match = OFFICER_STATUS_TABS.find((tab) => tab.value === raw)
  return match ? match.value : ALL_VALUE
}

export function OfficerMyClaimsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const statusFilter = parseStatusTab(searchParams.get('status'))

  const [page, setPage] = useState(0)
  const [typeFilter, setTypeFilter] = useState<ClaimType | typeof ALL_VALUE>(
    ALL_VALUE,
  )
  const [marketFilter, setMarketFilter] = useState<string>(ALL_VALUE)
  const [sort, setSort] = useState<string>('updatedAt,desc')

  const marketsQuery = useMarkets()
  const claimsQuery = useClaims(
    {
      scope: 'assigned',
      page,
      size: PAGE_SIZE,
      sort,
      status: statusFilter === ALL_VALUE ? undefined : statusFilter,
      type: typeFilter === ALL_VALUE ? undefined : typeFilter,
      market: marketFilter === ALL_VALUE ? undefined : marketFilter,
    },
    { refetchInterval: 30_000 },
  )

  const handleStatusChange = (nextStatus: ClaimStatus | typeof ALL_VALUE) => {
    const nextParams = new URLSearchParams(searchParams)
    if (nextStatus === ALL_VALUE) {
      nextParams.delete('status')
    } else {
      nextParams.set('status', nextStatus)
    }
    setSearchParams(nextParams, { replace: true })
    setPage(0)
  }

  const hasActiveFilters =
    statusFilter !== ALL_VALUE ||
    typeFilter !== ALL_VALUE ||
    marketFilter !== ALL_VALUE

  const resetFilters = () => {
    handleStatusChange(ALL_VALUE)
    setTypeFilter(ALL_VALUE)
    setMarketFilter(ALL_VALUE)
    setPage(0)
  }

  const selectedTypeLabel =
    typeFilter === ALL_VALUE ? 'All types' : formatClaimType(typeFilter)
  const selectedMarketLabel =
    marketFilter === ALL_VALUE ? 'All markets' : marketFilter
  const selectedSortLabel =
    SORT_OPTIONS.find((opt) => opt.value === sort)?.label ?? 'Recently updated'

  const claims = claimsQuery.data?.content ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title="My Claims"
        description="Claims currently assigned to you for review, information follow-up, decision, or settlement."
        actions={
          <Link
            to="/officer/queue"
            className={buttonVariants({ size: 'default' })}
          >
            <Inbox className="size-4" />
            Shared Queue
          </Link>
        }
      />

      <Card>
        <CardContent className="space-y-4">
          {/* Status filter tabs */}
          <div className="overflow-x-auto pb-1">
            <Tabs
              value={statusFilter}
              onValueChange={(value) => {
                if (typeof value === 'string') {
                  handleStatusChange(
                    value as ClaimStatus | typeof ALL_VALUE,
                  )
                }
              }}
            >
              <TabsList>
                {OFFICER_STATUS_TABS.map((tab) => (
                  <TabsTrigger key={tab.value} value={tab.value}>
                    {tab.label}
                  </TabsTrigger>
                ))}
              </TabsList>
            </Tabs>
          </div>

          {/* Secondary filters */}
          <div className="flex flex-wrap items-center gap-2.5">
            <Select
              value={typeFilter}
              onValueChange={(value) => {
                if (value) {
                  setTypeFilter(value as ClaimType | typeof ALL_VALUE)
                  setPage(0)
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

            <Select
              value={marketFilter}
              onValueChange={(value) => {
                if (value) {
                  setMarketFilter(value)
                  setPage(0)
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
              value={sort}
              onValueChange={(value) => {
                if (value) {
                  setSort(value)
                  setPage(0)
                }
              }}
            >
              <SelectTrigger className="w-48" aria-label="Sort claims">
                <SelectValue>{selectedSortLabel}</SelectValue>
              </SelectTrigger>
              <SelectContent>
                {SORT_OPTIONS.map((option) => (
                  <SelectItem key={option.value} value={option.value}>
                    {option.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>

            {hasActiveFilters ? (
              <Button variant="ghost" size="sm" onClick={resetFilters}>
                <RotateCcw className="size-3.5" />
                Clear filters
              </Button>
            ) : null}
          </div>

          {claimsQuery.isPending ? (
            <div className="space-y-3 py-2">
              {Array.from({ length: 5 }).map((_, index) => (
                <Skeleton key={index} className="h-11 w-full" />
              ))}
            </div>
          ) : claimsQuery.isError ? (
            <ErrorState
              error={claimsQuery.error}
              onRetry={() => {
                void claimsQuery.refetch()
              }}
            />
          ) : claims.length === 0 ? (
            hasActiveFilters ? (
              <EmptyState
                icon={Briefcase}
                title="No assigned claims match your filters"
                description="Try switching status tabs or clearing your filter criteria."
                action={
                  <Button variant="outline" size="sm" onClick={resetFilters}>
                    <RotateCcw className="size-3.5" />
                    Clear filters
                  </Button>
                }
              />
            ) : (
              <EmptyState
                icon={Briefcase}
                title="No claims assigned to you"
                description="Head to the shared queue to pick up pending claims for assessment."
                action={
                  <Link
                    to="/officer/queue"
                    className={buttonVariants({ size: 'default' })}
                  >
                    <Inbox className="size-4" />
                    Open Shared Queue
                  </Link>
                }
              />
            )
          ) : (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Reference</TableHead>
                    <TableHead>Claimant</TableHead>
                    <TableHead>Type</TableHead>
                    <TableHead>Market</TableHead>
                    <TableHead>Incident Date</TableHead>
                    <TableHead className="text-right">Estimated Loss</TableHead>
                    <TableHead className="text-right">Settlement</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Updated</TableHead>
                    <TableHead className="text-right">Action</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {claims.map((claim) => (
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
                      <TableCell>{formatClaimType(claim.claimType)}</TableCell>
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
                      <TableCell className="text-right text-muted-foreground">
                        <Money
                          amount={claim.settlementAmount}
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
                          Assess
                        </Link>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {claimsQuery.data ? (
                <PaginationControls
                  page={claimsQuery.data.page}
                  totalPages={claimsQuery.data.totalPages}
                  totalElements={claimsQuery.data.totalElements}
                  size={claimsQuery.data.size}
                  onPageChange={setPage}
                  isFetching={claimsQuery.isFetching}
                />
              ) : null}
            </>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
