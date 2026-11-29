import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import { Ban } from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { ErrorState } from '@/components/ErrorState'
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
import { ClaimHeaderCard } from '@/features/claims/components/ClaimHeaderCard'
import { ClaimTimeline } from '@/features/claims/components/ClaimTimeline'
import { InformationRequestsSection } from '@/features/claims/components/InformationRequestsSection'
import {
  claimKeys,
  useClaim,
  useClaimTimeline,
  useInformationRequests,
  useWithdrawClaim,
} from '@/features/claims/queries'
import { formatClaimType } from '@/features/claims/types'
import { DocumentList } from '@/features/documents/components/DocumentList'
import { DocumentUploadCard } from '@/features/documents/components/DocumentUploadCard'
import { useClaimDocuments } from '@/features/documents/queries'
import { parseProblem } from '@/lib/api'
import { formatDateTime } from '@/lib/format'

function DetailSkeleton() {
  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <Skeleton className="h-4 w-28" />
        <Skeleton className="h-8 w-64" />
        <Skeleton className="h-4 w-80" />
      </div>
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <Skeleton className="h-64 w-full rounded-xl" />
          <Skeleton className="h-48 w-full rounded-xl" />
        </div>
        <Skeleton className="h-96 w-full rounded-xl" />
      </div>
    </div>
  )
}

export function ClaimantClaimDetailPage() {
  const { id } = useParams<{ id: string }>()
  const queryClient = useQueryClient()

  const parsedId = id && /^\d+$/.test(id) ? Number(id) : undefined
  const claimQuery = useClaim(parsedId)
  const loadedClaimId = claimQuery.data ? parsedId : undefined

  const documentsQuery = useClaimDocuments(loadedClaimId)
  const timelineQuery = useClaimTimeline(loadedClaimId)
  const infoRequestsQuery = useInformationRequests(loadedClaimId)
  const withdrawMutation = useWithdrawClaim(parsedId ?? 0)

  const [withdrawOpen, setWithdrawOpen] = useState(false)
  const [withdrawError, setWithdrawError] = useState<string | null>(null)

  if (parsedId === undefined) {
    return (
      <div className="space-y-6">
        <PageHeader
          title="Claim Not Found"
          backTo={{ label: 'Back to My Claims', to: '/claimant/claims' }}
        />
        <ErrorState
          title="Claim not found"
          description="The requested claim identifier is invalid."
          action={
            <Link
              to="/claimant/claims"
              className={buttonVariants({ variant: 'default', size: 'sm' })}
            >
              Back to My Claims
            </Link>
          }
        />
      </div>
    )
  }

  if (claimQuery.isPending) {
    return <DetailSkeleton />
  }

  if (claimQuery.isError || !claimQuery.data) {
    const problem = parseProblem(claimQuery.error)
    const isForbidden =
      problem.status === 403 || problem.code === 'FORBIDDEN'
    const isNotFound =
      problem.status === 404 || problem.code === 'CLAIM_NOT_FOUND'

    return (
      <div className="space-y-6">
        <PageHeader
          title={
            isForbidden
              ? 'Access Restricted'
              : isNotFound
                ? 'Claim Not Found'
                : 'Unable to Load Claim'
          }
          backTo={{ label: 'Back to My Claims', to: '/claimant/claims' }}
        />
        <ErrorState
          error={claimQuery.error}
          title={
            isForbidden
              ? 'Access restricted'
              : isNotFound
                ? 'Claim not found'
                : undefined
          }
          description={
            isForbidden
              ? 'You do not have permission to view this claim.'
              : isNotFound
                ? 'This claim does not exist or you do not have access to view it.'
                : undefined
          }
          onRetry={
            isForbidden || isNotFound
              ? undefined
              : () => {
                  void claimQuery.refetch()
                }
          }
          action={
            <Link
              to="/claimant/claims"
              className={buttonVariants({ variant: 'default', size: 'sm' })}
            >
              Back to My Claims
            </Link>
          }
        />
      </div>
    )
  }

  const claim = claimQuery.data
  const canWithdraw = claim.allowedActions.includes('WITHDRAW')
  const canRespondInfo = claim.allowedActions.includes('RESPOND_INFORMATION')

  const handleWithdrawConfirm = async (reason: string) => {
    setWithdrawError(null)
    try {
      await withdrawMutation.mutateAsync({ reason })
      setWithdrawOpen(false)
      toast.success(`Claim ${claim.claimReference} has been withdrawn.`)
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setWithdrawError(problem.detail)
      toast.error(problem.detail)
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(claim.id),
      })
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        backTo={{ label: 'Back to My Claims', to: '/claimant/claims' }}
        title={claim.claimReference}
        meta={<StatusBadge status={claim.status} />}
        description={`${formatClaimType(claim.claimType)} claim · ${claim.market} (${claim.currency}) · Submitted ${formatDateTime(claim.createdAt)}`}
        actions={
          canWithdraw ? (
            <Button
              variant="destructive"
              size="default"
              onClick={() => {
                setWithdrawError(null)
                setWithdrawOpen(true)
              }}
            >
              <Ban className="size-4" />
              Withdraw Claim
            </Button>
          ) : undefined
        }
      />

      {/* Prominent open information request callout when RESPOND_INFORMATION is allowed */}
      {canRespondInfo ? (
        <InformationRequestsSection
          claimId={claim.id}
          allowedActions={claim.allowedActions}
          openInformationRequest={claim.openInformationRequest}
          requests={infoRequestsQuery.data}
          existingDocuments={documentsQuery.data}
          mode="open-only"
        />
      ) : null}

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Left main column */}
        <div className="space-y-6 lg:col-span-2">
          <ClaimHeaderCard claim={claim} />

          {/* Supporting documents */}
          <Card>
            <CardHeader>
              <CardTitle>Supporting Documents</CardTitle>
              <CardDescription>
                Files submitted as evidence for this claim.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <DocumentUploadCard
                claimId={claim.id}
                allowedActions={claim.allowedActions}
                currentDocumentCount={documentsQuery.data?.length ?? 0}
              />
              <DocumentList
                claimId={claim.id}
                documents={documentsQuery.data}
                isPending={documentsQuery.isPending}
                isError={documentsQuery.isError}
                error={documentsQuery.error}
                onRetry={() => {
                  void documentsQuery.refetch()
                }}
              />
            </CardContent>
          </Card>

          {/* Information requests history */}
          <InformationRequestsSection
            claimId={claim.id}
            allowedActions={claim.allowedActions}
            openInformationRequest={claim.openInformationRequest}
            requests={infoRequestsQuery.data}
            existingDocuments={documentsQuery.data}
            isPending={infoRequestsQuery.isPending}
            isError={infoRequestsQuery.isError}
            error={infoRequestsQuery.error}
            onRetry={() => {
              void infoRequestsQuery.refetch()
            }}
            mode="history-only"
          />
        </div>

        {/* Right column: chronological timeline */}
        <div className="lg:col-span-1">
          <Card className="lg:sticky lg:top-20">
            <CardHeader>
              <CardTitle>Claim Timeline</CardTitle>
              <CardDescription>
                Chronological status history for your claim.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <ClaimTimeline
                events={timelineQuery.data}
                currency={claim.currency}
                isPending={timelineQuery.isPending}
                isError={timelineQuery.isError}
                error={timelineQuery.error}
                onRetry={() => {
                  void timelineQuery.refetch()
                }}
              />
            </CardContent>
          </Card>
        </div>
      </div>

      <ConfirmDialog
        open={withdrawOpen}
        onOpenChange={(nextOpen) => {
          setWithdrawOpen(nextOpen)
          if (!nextOpen) {
            setWithdrawError(null)
          }
        }}
        title={`Withdraw claim ${claim.claimReference}?`}
        description="Withdrawing a claim is permanent and cannot be undone. The claim record will be retained for audit purposes."
        confirmLabel="Withdraw claim"
        variant="destructive"
        isPending={withdrawMutation.isPending}
        errorMessage={withdrawError}
        reasonRequired
        reasonLabel="Withdrawal reason"
        reasonPlaceholder="Explain why you are withdrawing this claim (e.g. repaired privately)..."
        reasonMinLength={5}
        reasonMaxLength={1000}
        onConfirm={handleWithdrawConfirm}
      />
    </div>
  )
}
