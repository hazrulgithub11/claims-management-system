import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { AlertTriangle } from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { claimKeys } from '@/features/claims/queries'
import type { ClaimDetail } from '@/features/claims/types'
import { useRejectClaim } from '@/features/decisions/queries'
import { parseProblem } from '@/lib/api'

interface RejectClaimDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  claim: ClaimDetail
  showManagerOverrideNotice?: boolean
  onRejected?: (updated: ClaimDetail) => void
}

export function RejectClaimDialog({
  open,
  onOpenChange,
  claim,
  showManagerOverrideNotice = false,
  onRejected,
}: RejectClaimDialogProps) {
  const queryClient = useQueryClient()
  const rejectMutation = useRejectClaim(claim.id)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const handleConfirm = async (reason: string) => {
    setErrorMessage(null)
    try {
      const updated = await rejectMutation.mutateAsync({ reason })
      onOpenChange(false)
      toast.success(`Claim ${updated.claimReference} has been rejected.`)
      onRejected?.(updated)
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setErrorMessage(problem.detail)
      toast.error(problem.detail)
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(claim.id),
      })
    }
  }

  return (
    <ConfirmDialog
      open={open}
      onOpenChange={(nextOpen) => {
        onOpenChange(nextOpen)
        if (!nextOpen) {
          setErrorMessage(null)
        }
      }}
      title={`Reject claim ${claim.claimReference}?`}
      description="Rejecting a claim is final and cannot be reversed. The rejection reason will be visible to the claimant."
      confirmLabel="Reject Claim"
      variant="destructive"
      isPending={rejectMutation.isPending}
      errorMessage={errorMessage}
      reasonRequired
      reasonLabel="Rejection reason"
      reasonPlaceholder="Provide a clear reason for rejecting this claim..."
      reasonMinLength={5}
      reasonMaxLength={1000}
      onConfirm={handleConfirm}
    >
      {showManagerOverrideNotice ? (
        <div
          role="status"
          className="flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-950"
        >
          <AlertTriangle className="mt-0.5 size-4 shrink-0 text-amber-700" />
          <p>
            <span className="font-semibold">Manager override:</span> This claim
            is currently awaiting information from the claimant. Rejecting it
            now will close the open information request and record you as the
            decision maker.
          </p>
        </div>
      ) : null}
    </ConfirmDialog>
  )
}
