import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { FileText, RotateCcw, Search, X } from 'lucide-react'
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
import { Input } from '@/components/ui/input'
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
import { useOfficers } from '@/features/assignments/queries'
import { useClaims, useMarkets } from '@/features/claims/queries'
import { ALL_CLAIM_TYPES, formatClaimType } from '@/features/claims/types'
import type { ClaimType } from '@/features/claims/types'
import { formatDate } from '@/lib/format'

const ALL_VALUE = 'ALL'
const PAGE_SIZE = 15

const SORT_OPTIONS = [
  { value: 'updatedAt,desc', label: 'Recently updated' },
  { value: 'createdAt,desc', label: 'Newest submitted' },
  { value: 'createdAt,asc', label: 'Oldest submitted' },
  { value: 'incidentDate,desc', label: 'Latest incident date' },
  { value: 'estimatedLoss,desc', label: 'Highest estimated loss' },
] as const

function parseStatusParam(
  raw: string | null,
): ClaimStatus | typeof ALL_VALUE {
  if (!raw) {
    return ALL_VALUE
  }
  return (ALL_CLAIM_STATUSES as readonly string[]).includes(raw)
    ? (raw as ClaimStatus)
    : ALL_VALUE
}

function parseTypeParam(raw: string | null): ClaimType | typeof ALL_VALUE {
  if (raw === 'MOTOR' || raw === 'PROPERTY') {
    return raw
  }
  return ALL_VALUE
}

export function ManagerClaimsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const statusFilter = parseStatusParam(searchParams.get('status'))
  const typeFilter = parseTypeParam(searchParams.get('type'))
  const marketFilter = searchParams.get('market') || ALL_VALUE

  const [page, setPage] = useState(0)
  const [searchInput, setSearchInput] = useState('')
  const [debouncedQuery, setDebouncedQuery] = useState('')
  const [officerFilter, setOfficerFilter] = useState<string>(ALL_VALUE)
  const [sort, setSort] = useState<string>('updatedAt,desc')

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuery(searchInput.trim())
      setPage(0)
    }, 300)
    return () => {
      window.clearTimeout(timer)
    }
  }, [searchInput])

  const marketsQuery = useMarkets()
  const officersQuery = useOfficers()

  const parsedOfficerId =
    officerFilter !== ALL_VALUE && /^\d+$/.test(officerFilter)
      ? Number(officerFilter)
      : undefined

  const claimsQuery = useClaims(
    {
      page,
      size: PAGE_SIZE,
      sort,
      q: debouncedQuery !== '' ? debouncedQuery : undefined,
      status: statusFilter === ALL_VALUE ? undefined : statusFilter,
      type: typeFilter === ALL_VALUE ? undefined : typeFilter,
      market: marketFilter === ALL_VALUE ? undefined : marketFilter,
      officerId: parsedOfficerId,
    },
    { refetchInterval: 30_000 },
  )

  const updateUrlParam = (key: string, value: string) => {
    const next = new URLSearchParams(searchParams)
    if (value === ALL_VALUE) {
      next.delete(key)
    } else {
      next.set(key, value)
    }
    setSearchParams(next, { replace: true })
    setPage(0)
  }

  const hasActiveFilters =
    searchInput.trim() !== '' ||
    statusFilter !== ALL_VALUE ||
    typeFilter !== ALL_VALUE ||
    marketFilter !== ALL_VALUE ||
    officerFilter !== ALL_VALUE

  const resetFilters = () => {
    setSearchInput('')
    setDebouncedQuery('')
    setOfficerFilter(ALL_VALUE)
    const next = new URLSearchParams(searchParams)
    next.delete('status')
    next.delete('type')
    next.delete('market')
    setSearchParams(next, { replace: true })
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

  const selectedOfficer = (officersQuery.data ?? []).find(
    (officer) => String(officer.id) === officerFilter,
  )
  const selectedOfficerLabel =
    officerFilter === ALL_VALUE
      ? 'All officers'
      : selectedOfficer
        ? selectedOfficer.name
        : 'Selected officer'

  const selectedSortLabel =
    SORT_OPTIONS.find((opt) => opt.value === sort)?.label ?? 'Recently updated'

  const claims = claimsQuery.data?.content ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title="All Claims"
        description="Search claims by reference or claimant name, filter across all markets and officers, and inspect or act on any claim."
      />

      <Card>
        <CardContent className="space-y-4">
          {/* Search and filter controls */}
          <div className="flex flex-col gap-3">
            <form
              onSubmit={(event) => {
                event.preventDefault()
                setDebouncedQuery(searchInput.trim())
                setPage(0)
              }}
              className="flex flex-wrap items-center gap-2.5"
            >
              <div className="relative min-w-60 flex-1 sm:max-w-sm">
                <Search className="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground" />
                <Input
                  type="search"
                  value={searchInput}
                  onChange={(event) => setSearchInput(event.target.value)}
                  placeholder="Search reference or claimant name..."
                  aria-label="Search claims by reference or claimant name"
                  className="pr-8 pl-8"
                />
                {searchInput !== '' ? (
                  <button
                    type="button"
                    aria-label="Clear search"
                    onClick={() => {
                      setSearchInput('')
                      setDebouncedQuery('')
                      setPage(0)
                    }}
                    className="absolute top-1/2 right-2 -translate-y-1/2 rounded p-0.5 text-muted-foreground hover:text-foreground"
                  >
                    <X className="size-3.5" />
                  </button>
                ) : null}
              </div>

              <Select
                value={statusFilter}
                onValueChange={(value) => {
                  if (value) {
                    updateUrlParam('status', value)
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
                    updateUrlParam('type', value)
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
                    updateUrlParam('market', value)
                  }
                }}
              >
                <SelectTrigger className="w-38" aria-label="Filter by market">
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
                value={officerFilter}
                onValueChange={(value) => {
                  if (value) {
                    setOfficerFilter(value)
                    setPage(0)
                  }
                }}
              >
                <SelectTrigger
                  className="w-46"
                  aria-label="Filter by assigned officer"
                >
                  <SelectValue>{selectedOfficerLabel}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={ALL_VALUE}>All officers</SelectItem>
                  {(officersQuery.data ?? []).map((officer) => (
                    <SelectItem key={officer.id} value={String(officer.id)}>
                      {officer.name} ({officer.activeClaims} active)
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
                <SelectTrigger className="w-46" aria-label="Sort claims">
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
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  onClick={resetFilters}
                >
                  <RotateCcw className="size-3.5" />
                  Clear filters
                </Button>
              ) : null}
            </form>
          </div>

          {/* Results table */}
          {claimsQuery.isPending ? (
            <div className="space-y-3 py-2">
              {Array.from({ length: 6 }).map((_, index) => (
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
                title="No claims match your search or filters"
                description="Try broadening your search text or clearing active filters."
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
                title="No claims found"
                description="Submitted claims across all markets will appear here."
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
                    <TableHead>Status</TableHead>
                    <TableHead className="text-right">Estimated Loss</TableHead>
                    <TableHead className="text-right">Settlement</TableHead>
                    <TableHead>Assigned Officer</TableHead>
                    <TableHead>Updated</TableHead>
                    <TableHead className="text-right">Action</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {claims.map((claim) => (
                    <TableRow key={claim.id}>
                      <TableCell className="font-medium">
                        <Link
                          to={`/manager/claims/${claim.id}`}
                          className="text-foreground underline-offset-4 hover:underline"
                        >
                          {claim.claimReference}
                        </Link>
                      </TableCell>
                      <TableCell>{claim.claimantName ?? '—'}</TableCell>
                      <TableCell>{formatClaimType(claim.claimType)}</TableCell>
                      <TableCell>{claim.market}</TableCell>
                      <TableCell>
                        <StatusBadge status={claim.status} />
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
                      <TableCell className="text-muted-foreground">
                        {claim.currentOfficerName ?? 'Unassigned'}
                      </TableCell>
                      <TableCell className="text-muted-foreground tabular-nums">
                        {formatDate(claim.updatedAt)}
                      </TableCell>
                      <TableCell className="text-right">
                        <Link
                          to={`/manager/claims/${claim.id}`}
                          className={buttonVariants({
                            variant: 'ghost',
                            size: 'xs',
                          })}
                        >
                          Review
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
