import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { Money } from '@/components/Money'
import { claimKeys } from '@/features/claims/queries'
import type { ClaimDetail } from '@/features/claims/types'
import { useSettleClaim } from '@/features/decisions/queries'
import { parseProblem } from '@/lib/api'

interface SettleClaimDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  claim: ClaimDetail
  onSettled?: (updated: ClaimDetail) => void
}

export function SettleClaimDialog({
  open,
  onOpenChange,
  claim,
  onSettled,
}: SettleClaimDialogProps) {
  const queryClient = useQueryClient()
  const settleMutation = useSettleClaim(claim.id)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  const handleConfirm = async (note: string) => {
    setErrorMessage(null)
    try {
      const updated = await settleMutation.mutateAsync(
        note !== '' ? { note } : undefined,
      )
      onOpenChange(false)
      toast.success(`Claim ${updated.claimReference} marked as settled.`)
      onSettled?.(updated)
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
      title={`Mark claim ${claim.claimReference} as settled?`}
      description="This action permanently completes the claim and records settlement at the approved amount."
      confirmLabel="Confirm Settlement"
      variant="default"
      isPending={settleMutation.isPending}
      errorMessage={errorMessage}
      reasonOptional
      reasonLabel="Settlement note"
      reasonPlaceholder="Optional payment reference or disbursement note..."
      reasonMaxLength={1000}
      onConfirm={handleConfirm}
    >
      <div className="rounded-lg border bg-muted/30 p-3 text-sm">
        <p className="text-xs text-muted-foreground">
          Approved Settlement Amount (fixed)
        </p>
        <p className="mt-0.5 text-base font-semibold text-foreground">
          <Money amount={claim.settlementAmount} currency={claim.currency} />
        </p>
      </div>
    </ConfirmDialog>
  )
}
