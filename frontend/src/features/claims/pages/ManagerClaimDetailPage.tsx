import { useState } from 'react'
import { Link, useParams } from 'react-router'
import {
  AlertTriangle,
  ArrowLeftRight,
  CheckCircle2,
  XCircle,
} from 'lucide-react'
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
import { AssignmentHistorySection } from '@/features/assignments/components/AssignmentHistorySection'
import { ReassignClaimDialog } from '@/features/assignments/components/ReassignClaimDialog'
import { ClaimHeaderCard } from '@/features/claims/components/ClaimHeaderCard'
import { ClaimTimeline } from '@/features/claims/components/ClaimTimeline'
import { InformationRequestsSection } from '@/features/claims/components/InformationRequestsSection'
import {
  useClaim,
  useClaimTimeline,
  useInformationRequests,
} from '@/features/claims/queries'
import { formatClaimType } from '@/features/claims/types'
import { ApproveClaimDialog } from '@/features/decisions/components/ApproveClaimDialog'
import { RejectClaimDialog } from '@/features/decisions/components/RejectClaimDialog'
import { DocumentList } from '@/features/documents/components/DocumentList'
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
          <Skeleton className="h-44 w-full rounded-xl" />
          <Skeleton className="h-44 w-full rounded-xl" />
        </div>
        <Skeleton className="h-96 w-full rounded-xl" />
      </div>
    </div>
  )
}

export function ManagerClaimDetailPage() {
  const { id } = useParams<{ id: string }>()

  const parsedId = id && /^\d+$/.test(id) ? Number(id) : undefined
  const claimQuery = useClaim(parsedId)
  const loadedClaimId = claimQuery.data ? parsedId : undefined

  const documentsQuery = useClaimDocuments(loadedClaimId)
  const timelineQuery = useClaimTimeline(loadedClaimId)
  const infoRequestsQuery = useInformationRequests(loadedClaimId)

  const [approveOpen, setApproveOpen] = useState(false)
  const [rejectOpen, setRejectOpen] = useState(false)
  const [reassignOpen, setReassignOpen] = useState(false)

  if (parsedId === undefined) {
    return (
      <div className="space-y-6">
        <PageHeader
          title="Claim Not Found"
          backTo={{ label: 'Back to All Claims', to: '/manager/claims' }}
        />
        <ErrorState
          title="Claim not found"
          description="The requested claim identifier is invalid."
          action={
            <Link
              to="/manager/claims"
              className={buttonVariants({ variant: 'default', size: 'sm' })}
            >
              Back to All Claims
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
          backTo={{ label: 'Back to All Claims', to: '/manager/claims' }}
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
                ? 'This claim does not exist or could not be found.'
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
              to="/manager/claims"
              className={buttonVariants({ variant: 'default', size: 'sm' })}
            >
              Back to All Claims
            </Link>
          }
        />
      </div>
    )
  }

  const claim = claimQuery.data
  const actions = new Set(claim.allowedActions)

  const canApprove = actions.has('APPROVE')
  const canReject = actions.has('REJECT')
  const canReassign = actions.has('REASSIGN')
  const hasAnyAction = canApprove || canReject || canReassign

  const isInfoRequestedOverride =
    claim.status === 'INFORMATION_REQUESTED' && (canApprove || canReject)

  return (
    <div className="space-y-6">
      <PageHeader
        backTo={{ label: 'Back to All Claims', to: '/manager/claims' }}
        title={claim.claimReference}
        meta={<StatusBadge status={claim.status} />}
        description={`${formatClaimType(claim.claimType)} claim · ${claim.market} (${claim.currency}) · Submitted ${formatDateTime(claim.createdAt)}`}
        actions={
          hasAnyAction ? (
            <>
              {canReassign ? (
                <Button
                  variant="outline"
                  size="default"
                  onClick={() => setReassignOpen(true)}
                >
                  <ArrowLeftRight className="size-4" />
                  Reassign
                </Button>
              ) : null}

              {canReject ? (
                <Button
                  variant="destructive"
                  size="default"
                  onClick={() => setRejectOpen(true)}
                >
                  <XCircle className="size-4" />
                  Reject
                </Button>
              ) : null}

              {canApprove ? (
                <Button
                  variant="default"
                  size="default"
                  onClick={() => setApproveOpen(true)}
                >
                  <CheckCircle2 className="size-4" />
                  Approve
                </Button>
              ) : null}
            </>
          ) : undefined
        }
      />

      {isInfoRequestedOverride ? (
        <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50/70 px-4 py-3 text-sm text-amber-950">
          <AlertTriangle className="mt-0.5 size-4 shrink-0 text-amber-700" />
          <p>
            This claim is awaiting a claimant response to an open information
            request. As a manager, you may still approve or reject it as an
            override (which will automatically close the open request), or
            reassign it to another officer.
          </p>
        </div>
      ) : null}

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Left main column */}
        <div className="space-y-6 lg:col-span-2">
          <ClaimHeaderCard claim={claim} showClaimant />

          <Card>
            <CardHeader>
              <CardTitle>Supporting Documents</CardTitle>
              <CardDescription>
                Read-only view of files uploaded by the claimant.
              </CardDescription>
            </CardHeader>
            <CardContent>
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
            mode="all"
          />

          <AssignmentHistorySection claimId={claim.id} />
        </div>

        {/* Right sticky column */}
        <div className="lg:col-span-1">
          <Card className="lg:sticky lg:top-20">
            <CardHeader>
              <CardTitle>Claim Timeline</CardTitle>
              <CardDescription>
                Full chronological audit trail for this claim.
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

      <ApproveClaimDialog
        open={approveOpen}
        onOpenChange={setApproveOpen}
        claim={claim}
        showManagerOverrideNotice={claim.status === 'INFORMATION_REQUESTED'}
      />

      <RejectClaimDialog
        open={rejectOpen}
        onOpenChange={setRejectOpen}
        claim={claim}
        showManagerOverrideNotice={claim.status === 'INFORMATION_REQUESTED'}
      />

      <ReassignClaimDialog
        open={reassignOpen}
        onOpenChange={setReassignOpen}
        claim={claim}
      />
    </div>
  )
}
