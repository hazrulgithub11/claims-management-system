import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { useReleaseClaim } from '@/features/assignments/queries'
import { claimKeys } from '@/features/claims/queries'
import type { ClaimDetail } from '@/features/claims/types'
import { parseProblem } from '@/lib/api'

interface ReleaseClaimDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  claim: ClaimDetail
  onReleased?: (updated: ClaimDetail) => void
}

export function ReleaseClaimDialog({
  open,
  onOpenChange,
  claim,
  onReleased,
}: ReleaseClaimDialogProps) {
  const queryClient = useQueryClient()
  const releaseMutation = useReleaseClaim(claim.id)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const handleConfirm = async (reason: string) => {
    setErrorMessage(null)
    try {
      const updated = await releaseMutation.mutateAsync({ reason })
      onOpenChange(false)
      toast.success(
        `Claim ${updated.claimReference} returned to the shared queue.`,
      )
      onReleased?.(updated)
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
      title={`Release claim ${claim.claimReference} back to queue?`}
      description="This claim will be unassigned from you and returned to Pending Assignment for another officer to pick up. Your reason is recorded in assignment history."
      confirmLabel="Release to Queue"
      variant="default"
      isPending={releaseMutation.isPending}
      errorMessage={errorMessage}
      reasonRequired
      reasonLabel="Release reason"
      reasonPlaceholder="Explain why you are releasing this claim (e.g. conflict of interest, specialist required)..."
      reasonMinLength={5}
      reasonMaxLength={1000}
      onConfirm={handleConfirm}
    />
  )
}
