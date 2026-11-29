import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { claimKeys, useRequestInformation } from '@/features/claims/queries'
import type { ClaimDetail } from '@/features/claims/types'
import { parseProblem } from '@/lib/api'

interface RequestInformationDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  claim: ClaimDetail
  onRequested?: (updated: ClaimDetail) => void
}

export function RequestInformationDialog({
  open,
  onOpenChange,
  claim,
  onRequested,
}: RequestInformationDialogProps) {
  const queryClient = useQueryClient()
  const requestMutation = useRequestInformation(claim.id)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const handleConfirm = async (message: string) => {
    setErrorMessage(null)
    try {
      const updated = await requestMutation.mutateAsync({ message })
      onOpenChange(false)
      toast.success(
        `Information request sent for claim ${updated.claimReference}.`,
      )
      onRequested?.(updated)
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
      title={`Request information on ${claim.claimReference}`}
      description="The claim status will move to Info Requested until the claimant submits their response."
      confirmLabel="Send Request"
      variant="default"
      isPending={requestMutation.isPending}
      errorMessage={errorMessage}
      reasonRequired
      reasonLabel="Message to claimant"
      reasonPlaceholder="Specify the additional documents or details needed to complete your assessment..."
      reasonMinLength={5}
      reasonMaxLength={2000}
      onConfirm={handleConfirm}
    />
  )
}
