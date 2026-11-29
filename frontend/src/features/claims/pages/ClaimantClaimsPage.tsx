import { useState } from 'react'
import { Link } from 'react-router'
import { FilePlus2, FileText, RotateCcw } from 'lucide-react'
import { ALL_CLAIM_STATUSES, CLAIM_STATUS_META } from '@/components/claimStatus'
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
import { useClaims, useMarkets } from '@/features/claims/queries'
import { ALL_CLAIM_TYPES, formatClaimType } from '@/features/claims/types'
import type { ClaimType } from '@/features/claims/types'
import { formatDate } from '@/lib/format'

const ALL_VALUE = 'ALL'
const PAGE_SIZE = 10

const SORT_OPTIONS = [
  { value: 'createdAt,desc', label: 'Newest submitted' },
  { value: 'createdAt,asc', label: 'Oldest submitted' },
  { value: 'updatedAt,desc', label: 'Recently updated' },
  { value: 'incidentDate,desc', label: 'Latest incident date' },
  { value: 'estimatedLoss,desc', label: 'Highest estimated loss' },
] as const

export function ClaimantClaimsPage() {
  const [page, setPage] = useState(0)
  const [statusFilter, setStatusFilter] = useState<ClaimStatus | typeof ALL_VALUE>(
    ALL_VALUE,
  )
  const [typeFilter, setTypeFilter] = useState<ClaimType | typeof ALL_VALUE>(
    ALL_VALUE,
  )
  const [marketFilter, setMarketFilter] = useState<string>(ALL_VALUE)
  const [sort, setSort] = useState<string>('createdAt,desc')

  const marketsQuery = useMarkets()
  const claimsQuery = useClaims(
    {
      page,
      size: PAGE_SIZE,
      sort,
      status: statusFilter === ALL_VALUE ? undefined : statusFilter,
      type: typeFilter === ALL_VALUE ? undefined : typeFilter,
      market: marketFilter === ALL_VALUE ? undefined : marketFilter,
    },
    { refetchInterval: 30_000 },
  )

  const hasActiveFilters =
    statusFilter !== ALL_VALUE ||
    typeFilter !== ALL_VALUE ||
    marketFilter !== ALL_VALUE

  const resetFilters = () => {
    setStatusFilter(ALL_VALUE)
    setTypeFilter(ALL_VALUE)
    setMarketFilter(ALL_VALUE)
    setPage(0)
  }

  const selectedStatusLabel =
    statusFilter === ALL_VALUE
      ? 'All statuses'
      : CLAIM_STATUS_META[statusFilter].label

  const selectedTypeLabel =
    typeFilter === ALL_VALUE ? 'All types' : formatClaimType(typeFilter)

  const selectedMarketLabel =
    marketFilter === ALL_VALUE ? 'All markets' : marketFilter

  const selectedSortLabel =
    SORT_OPTIONS.find((opt) => opt.value === sort)?.label ?? 'Newest submitted'

  const claims = claimsQuery.data?.content ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title="My Claims"
        description="Review all claims you have submitted, filter by status or market, and open any claim for full details."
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

      <Card>
        <CardContent className="space-y-4">
          {/* Filter controls */}
          <div className="flex flex-wrap items-center gap-2.5">
            <Select
              value={statusFilter}
              onValueChange={(value) => {
                if (value) {
                  setStatusFilter(value as ClaimStatus | typeof ALL_VALUE)
                  setPage(0)
                }
              }}
            >
              <SelectTrigger className="w-44" aria-label="Filter by status">
                <SelectValue>{selectedStatusLabel}</SelectValue>
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL_VALUE}>All statuses</SelectItem>
                {ALL_CLAIM_STATUSES.map((status) => (
                  <SelectItem key={status} value={status}>
                    {CLAIM_STATUS_META[status].label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>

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
              <SelectTrigger className="w-36" aria-label="Filter by market">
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

          {/* Table content */}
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
                icon={FileText}
                title="No claims match your filters"
                description="Try adjusting or clearing your filter criteria to see all of your claims."
                action={
                  <Button variant="outline" size="sm" onClick={resetFilters}>
                    <RotateCcw className="size-3.5" />
                    Clear filters
                  </Button>
                }
              />
            ) : (
              <EmptyState
                icon={FileText}
                title="You have not submitted any claims yet"
                description="Report a motor or property incident to begin your claim."
                action={
                  <Link
                    to="/claimant/claims/new"
                    className={buttonVariants({ size: 'default' })}
                  >
                    <FilePlus2 className="size-4" />
                    Submit New Claim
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
                    <TableHead>Type</TableHead>
                    <TableHead>Market</TableHead>
                    <TableHead>Incident Date</TableHead>
                    <TableHead className="text-right">Estimated Loss</TableHead>
                    <TableHead className="text-right">Settlement</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Submitted</TableHead>
                    <TableHead className="text-right">Details</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {claims.map((claim) => (
                    <TableRow key={claim.id}>
                      <TableCell className="font-medium">
                        <Link
                          to={`/claimant/claims/${claim.id}`}
                          className="text-foreground underline-offset-4 hover:underline"
                        >
                          {claim.claimReference}
                        </Link>
                      </TableCell>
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
                        {formatDate(claim.createdAt)}
                      </TableCell>
                      <TableCell className="text-right">
                        <Link
                          to={`/claimant/claims/${claim.id}`}
                          className={buttonVariants({
                            variant: 'ghost',
                            size: 'xs',
                          })}
                        >
                          View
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
