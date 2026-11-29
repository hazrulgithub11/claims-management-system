import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import { Hand, Inbox, Loader2, RefreshCw, RotateCcw } from 'lucide-react'
import { toast } from 'sonner'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Money } from '@/components/Money'
import { PageHeader } from '@/components/PageHeader'
import { PaginationControls } from '@/components/PaginationControls'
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
import {
  assignmentKeys,
  usePickUpClaim,
  useQueue,
} from '@/features/assignments/queries'
import { useMarkets } from '@/features/claims/queries'
import { ALL_CLAIM_TYPES, formatClaimType } from '@/features/claims/types'
import type { ClaimType } from '@/features/claims/types'
import { parseProblem } from '@/lib/api'
import { formatDate, formatDateTime } from '@/lib/format'

const ALL_VALUE = 'ALL'
const PAGE_SIZE = 15

export function OfficerQueuePage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const [page, setPage] = useState(0)
  const [typeFilter, setTypeFilter] = useState<ClaimType | typeof ALL_VALUE>(
    ALL_VALUE,
  )
  const [marketFilter, setMarketFilter] = useState<string>(ALL_VALUE)

  const marketsQuery = useMarkets()
  const queueQuery = useQueue(
    {
      page,
      size: PAGE_SIZE,
      type: typeFilter === ALL_VALUE ? undefined : typeFilter,
      market: marketFilter === ALL_VALUE ? undefined : marketFilter,
    },
    { refetchInterval: 15_000 },
  )
  const pickUpMutation = usePickUpClaim()

  const hasActiveFilters =
    typeFilter !== ALL_VALUE || marketFilter !== ALL_VALUE

  const resetFilters = () => {
    setTypeFilter(ALL_VALUE)
    setMarketFilter(ALL_VALUE)
    setPage(0)
  }

  const handlePickUp = async (claimId: number) => {
    try {
      const assigned = await pickUpMutation.mutateAsync(claimId)
      toast.success(`Claim ${assigned.claimReference} assigned to you.`)
      navigate(`/officer/claims/${assigned.id}`)
    } catch (error: unknown) {
      const problem = parseProblem(error)
      if (
        problem.status === 409 &&
        problem.code === 'CLAIM_ALREADY_ASSIGNED'
      ) {
        toast.error('This claim was just picked up by another officer.')
      } else if (problem.status === 409) {
        toast.error(
          problem.detail || 'This claim is no longer available in the queue.',
        )
      } else {
        toast.error(problem.detail)
      }
      await queryClient.invalidateQueries({
        queryKey: assignmentKeys.queueRoot,
      })
      void queueQuery.refetch()
    }
  }

  const selectedTypeLabel =
    typeFilter === ALL_VALUE ? 'All types' : formatClaimType(typeFilter)
  const selectedMarketLabel =
    marketFilter === ALL_VALUE ? 'All markets' : marketFilter

  const claims = queueQuery.data?.content ?? []
  const totalInQueue = queueQuery.data?.totalElements ?? 0

  return (
    <div className="space-y-6">
      <PageHeader
        title="Shared Queue"
        description="Unassigned claims waiting for pickup, ordered oldest first (FIFO)."
        actions={
          <Button
            variant="outline"
            size="sm"
            onClick={() => {
              void queueQuery.refetch()
            }}
            disabled={queueQuery.isFetching}
          >
            <RefreshCw
              className={
                queueQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'
              }
            />
            Refresh
          </Button>
        }
      />

      <Card>
        <CardContent className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2.5">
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

              {hasActiveFilters ? (
                <Button variant="ghost" size="sm" onClick={resetFilters}>
                  <RotateCcw className="size-3.5" />
                  Clear filters
                </Button>
              ) : null}
            </div>

            {!queueQuery.isPending && !queueQuery.isError ? (
              <p className="text-xs text-muted-foreground tabular-nums">
                {totalInQueue} {totalInQueue === 1 ? 'claim' : 'claims'} waiting
                · Oldest first
              </p>
            ) : null}
          </div>

          {queueQuery.isPending ? (
            <div className="space-y-3 py-2">
              {Array.from({ length: 5 }).map((_, index) => (
                <Skeleton key={index} className="h-11 w-full" />
              ))}
            </div>
          ) : queueQuery.isError ? (
            <ErrorState
              error={queueQuery.error}
              onRetry={() => {
                void queueQuery.refetch()
              }}
            />
          ) : claims.length === 0 ? (
            hasActiveFilters ? (
              <EmptyState
                icon={Inbox}
                title="No queued claims match your filters"
                description="Try clearing your type or market filter to view all pending claims."
                action={
                  <Button variant="outline" size="sm" onClick={resetFilters}>
                    <RotateCcw className="size-3.5" />
                    Clear filters
                  </Button>
                }
              />
            ) : (
              <EmptyState
                icon={Inbox}
                title="The shared queue is clear"
                description="There are currently no unassigned claims waiting for pickup."
                action={
                  <Link
                    to="/officer/claims"
                    className={buttonVariants({
                      variant: 'outline',
                      size: 'sm',
                    })}
                  >
                    Go to My Claims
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
                    <TableHead>Submitted (FIFO)</TableHead>
                    <TableHead className="text-right">Action</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {claims.map((claim) => {
                    const isPickingThis =
                      pickUpMutation.isPending &&
                      pickUpMutation.variables === claim.id

                    return (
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
                        <TableCell className="tabular-nums">
                          {formatDate(claim.incidentDate)}
                        </TableCell>
                        <TableCell className="text-right">
                          <Money
                            amount={claim.estimatedLoss}
                            currency={claim.currency}
                          />
                        </TableCell>
                        <TableCell className="text-muted-foreground tabular-nums">
                          {formatDateTime(claim.createdAt)}
                        </TableCell>
                        <TableCell className="text-right">
                          <div className="flex items-center justify-end gap-1.5">
                            <Link
                              to={`/officer/claims/${claim.id}`}
                              className={buttonVariants({
                                variant: 'ghost',
                                size: 'xs',
                              })}
                            >
                              Preview
                            </Link>
                            <Button
                              size="xs"
                              disabled={pickUpMutation.isPending}
                              onClick={() => {
                                void handlePickUp(claim.id)
                              }}
                            >
                              {isPickingThis ? (
                                <>
                                  <Loader2 className="size-3.5 animate-spin" />
                                  Picking up...
                                </>
                              ) : (
                                <>
                                  <Hand className="size-3.5" />
                                  Pick up
                                </>
                              )}
                            </Button>
                          </div>
                        </TableCell>
                      </TableRow>
                    )
                  })}
                </TableBody>
              </Table>

              {queueQuery.data ? (
                <PaginationControls
                  page={queueQuery.data.page}
                  totalPages={queueQuery.data.totalPages}
                  totalElements={queueQuery.data.totalElements}
                  size={queueQuery.data.size}
                  onPageChange={setPage}
                  isFetching={queueQuery.isFetching}
                />
              ) : null}
            </>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
