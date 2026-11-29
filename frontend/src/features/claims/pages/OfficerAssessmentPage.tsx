import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import {
  CheckCircle2,
  Clock,
  FileCheck,
  Hand,
  HelpCircle,
  Inbox,
  Loader2,
  RotateCcw,
  XCircle,
} from 'lucide-react'
import { toast } from 'sonner'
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
import { ReleaseClaimDialog } from '@/features/assignments/components/ReleaseClaimDialog'
import {
  assignmentKeys,
  usePickUpClaim,
} from '@/features/assignments/queries'
import { ClaimHeaderCard } from '@/features/claims/components/ClaimHeaderCard'
import { ClaimTimeline } from '@/features/claims/components/ClaimTimeline'
import { InformationRequestsSection } from '@/features/claims/components/InformationRequestsSection'
import { RequestInformationDialog } from '@/features/claims/components/RequestInformationDialog'
import {
  claimKeys,
  useClaim,
  useClaimTimeline,
  useInformationRequests,
} from '@/features/claims/queries'
import { formatClaimType } from '@/features/claims/types'
import { ApproveClaimDialog } from '@/features/decisions/components/ApproveClaimDialog'
import { RejectClaimDialog } from '@/features/decisions/components/RejectClaimDialog'
import { SettleClaimDialog } from '@/features/decisions/components/SettleClaimDialog'
import { DocumentList } from '@/features/documents/components/DocumentList'
import { useClaimDocuments } from '@/features/documents/queries'
import { parseProblem } from '@/lib/api'
import { formatDateTime } from '@/lib/format'

function AssessmentSkeleton() {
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

export function OfficerAssessmentPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const parsedId = id && /^\d+$/.test(id) ? Number(id) : undefined
  const claimQuery = useClaim(parsedId)
  const loadedClaimId = claimQuery.data ? parsedId : undefined

  const documentsQuery = useClaimDocuments(loadedClaimId)
  const timelineQuery = useClaimTimeline(loadedClaimId)
  const infoRequestsQuery = useInformationRequests(loadedClaimId)
  const pickUpMutation = usePickUpClaim()

  const [requestInfoOpen, setRequestInfoOpen] = useState(false)
  const [approveOpen, setApproveOpen] = useState(false)
  const [rejectOpen, setRejectOpen] = useState(false)
  const [settleOpen, setSettleOpen] = useState(false)
  const [releaseOpen, setReleaseOpen] = useState(false)

  if (parsedId === undefined) {
    return (
      <div className="space-y-6">
        <PageHeader
          title="Claim Not Found"
          backTo={{ label: 'Back to My Claims', to: '/officer/claims' }}
        />
        <ErrorState
          title="Claim not found"
          description="The requested claim identifier is invalid."
          action={
            <Link
              to="/officer/claims"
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
    return <AssessmentSkeleton />
  }

  if (claimQuery.isError || !claimQuery.data) {
    const problem = parseProblem(claimQuery.error)
    const isForbidden =
      problem.status === 403 ||
      problem.code === 'CLAIM_NOT_ASSIGNED_TO_YOU' ||
      problem.code === 'FORBIDDEN'
    const isNotFound =
      problem.status === 404 || problem.code === 'CLAIM_NOT_FOUND'

    return (
      <div className="space-y-6">
        <PageHeader
          title={
            isForbidden
              ? 'Claim Assigned to Another Officer'
              : isNotFound
                ? 'Claim Not Found'
                : 'Unable to Load Claim'
          }
          backTo={{ label: 'Back to My Claims', to: '/officer/claims' }}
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
              ? 'This claim is currently assigned to another officer. Officers can only view claims in the shared queue or claims assigned to themselves.'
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
            <div className="flex flex-wrap items-center justify-center gap-2">
              <Link
                to="/officer/claims"
                className={buttonVariants({ variant: 'default', size: 'sm' })}
              >
                Back to My Claims
              </Link>
              <Link
                to="/officer/queue"
                className={buttonVariants({ variant: 'outline', size: 'sm' })}
              >
                Open Shared Queue
              </Link>
            </div>
          }
        />
      </div>
    )
  }

  const claim = claimQuery.data
  const actions = new Set(claim.allowedActions)

  const canAssign = actions.has('ASSIGN')
  const canRequestInfo = actions.has('REQUEST_INFORMATION')
  const canApprove = actions.has('APPROVE')
  const canReject = actions.has('REJECT')
  const canSettle = actions.has('SETTLE')
  const canRelease = actions.has('RELEASE')

  const hasAnyAction =
    canAssign ||
    canRequestInfo ||
    canApprove ||
    canReject ||
    canSettle ||
    canRelease

  const backTarget =
    claim.status === 'PENDING_ASSIGNMENT'
      ? { label: 'Back to Shared Queue', to: '/officer/queue' }
      : { label: 'Back to My Claims', to: '/officer/claims' }

  const handlePickUp = async () => {
    try {
      const assigned = await pickUpMutation.mutateAsync(claim.id)
      toast.success(`Claim ${assigned.claimReference} assigned to you.`)
    } catch (error: unknown) {
      const problem = parseProblem(error)
      if (
        problem.status === 409 &&
        problem.code === 'CLAIM_ALREADY_ASSIGNED'
      ) {
        toast.error('This claim was just picked up by another officer.')
        void queryClient.invalidateQueries({
          queryKey: assignmentKeys.queueRoot,
        })
        navigate('/officer/queue')
        return
      }
      toast.error(problem.detail)
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(claim.id),
      })
      void queryClient.invalidateQueries({
        queryKey: assignmentKeys.queueRoot,
      })
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        backTo={backTarget}
        title={claim.claimReference}
        meta={<StatusBadge status={claim.status} />}
        description={`${formatClaimType(claim.claimType)} claim · ${claim.market} (${claim.currency}) · Submitted ${formatDateTime(claim.createdAt)}`}
        actions={
          hasAnyAction ? (
            <>
              {canAssign ? (
                <Button
                  size="default"
                  disabled={pickUpMutation.isPending}
                  onClick={() => {
                    void handlePickUp()
                  }}
                >
                  {pickUpMutation.isPending ? (
                    <>
                      <Loader2 className="size-4 animate-spin" />
                      Picking up...
                    </>
                  ) : (
                    <>
                      <Hand className="size-4" />
                      Pick Up Claim
                    </>
                  )}
                </Button>
              ) : null}

              {canRequestInfo ? (
                <Button
                  variant="outline"
                  size="default"
                  onClick={() => setRequestInfoOpen(true)}
                >
                  <HelpCircle className="size-4" />
                  Request Information
                </Button>
              ) : null}

              {canRelease ? (
                <Button
                  variant="outline"
                  size="default"
                  onClick={() => setReleaseOpen(true)}
                >
                  <RotateCcw className="size-4" />
                  Release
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

              {canSettle ? (
                <Button
                  variant="default"
                  size="default"
                  onClick={() => setSettleOpen(true)}
                >
                  <FileCheck className="size-4" />
                  Mark Settled
                </Button>
              ) : null}
            </>
          ) : undefined
        }
      />

      {canAssign && claim.status === 'PENDING_ASSIGNMENT' ? (
        <div className="flex flex-col justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50/70 px-4 py-3 text-sm sm:flex-row sm:items-center">
          <div className="flex items-start gap-2.5 text-amber-950">
            <Inbox className="mt-0.5 size-4 shrink-0 text-amber-700" />
            <p>
              This claim is currently unassigned in the shared queue. Pick it up
              to take ownership and unlock assessment actions.
            </p>
          </div>
          <Button
            size="sm"
            className="shrink-0"
            disabled={pickUpMutation.isPending}
            onClick={() => {
              void handlePickUp()
            }}
          >
            {pickUpMutation.isPending ? (
              <>
                <Loader2 className="size-3.5 animate-spin" />
                Picking up...
              </>
            ) : (
              <>
                <Hand className="size-3.5" />
                Pick Up Claim
              </>
            )}
          </Button>
        </div>
      ) : null}

      {claim.status === 'INFORMATION_REQUESTED' ? (
        <div className="flex items-start gap-2.5 rounded-xl border border-orange-200 bg-orange-50/70 px-4 py-3 text-sm text-orange-950">
          <Clock className="mt-0.5 size-4 shrink-0 text-orange-700" />
          <p>
            Waiting for the claimant to reply to your open information request.
            Decision and release actions will become available again once a
            response is submitted.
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

      <RequestInformationDialog
        open={requestInfoOpen}
        onOpenChange={setRequestInfoOpen}
        claim={claim}
      />

      <ApproveClaimDialog
        open={approveOpen}
        onOpenChange={setApproveOpen}
        claim={claim}
      />

      <RejectClaimDialog
        open={rejectOpen}
        onOpenChange={setRejectOpen}
        claim={claim}
      />

      <SettleClaimDialog
        open={settleOpen}
        onOpenChange={setSettleOpen}
        claim={claim}
      />

      <ReleaseClaimDialog
        open={releaseOpen}
        onOpenChange={setReleaseOpen}
        claim={claim}
        onReleased={() => {
          navigate('/officer/queue')
        }}
      />
    </div>
  )
}
