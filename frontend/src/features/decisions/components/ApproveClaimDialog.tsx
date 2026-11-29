import { useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, AlertTriangle, CheckCircle2, Loader2 } from 'lucide-react'
import { toast } from 'sonner'
import { Money } from '@/components/Money'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { claimKeys } from '@/features/claims/queries'
import type { ClaimDetail } from '@/features/claims/types'
import { useApproveClaim } from '@/features/decisions/queries'
import { approveClaimSchema } from '@/features/decisions/schemas'
import type { ApproveClaimFormValues } from '@/features/decisions/schemas'
import { parseProblem } from '@/lib/api'

interface ApproveClaimDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  claim: ClaimDetail
  showManagerOverrideNotice?: boolean
  onApproved?: (updated: ClaimDetail) => void
}

interface ApproveClaimDialogBodyProps {
  claim: ClaimDetail
  showManagerOverrideNotice: boolean
  onClose: () => void
  onApproved?: (updated: ClaimDetail) => void
}

function ApproveClaimDialogBody({
  claim,
  showManagerOverrideNotice,
  onClose,
  onApproved,
}: ApproveClaimDialogBodyProps) {
  const queryClient = useQueryClient()
  const approveMutation = useApproveClaim(claim.id)
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ApproveClaimFormValues>({
    resolver: zodResolver(approveClaimSchema),
    defaultValues: {
      settlementAmount: '',
      note: '',
    },
  })

  const noteValue = useWatch({ control, name: 'note' })
  const isBusy = isSubmitting || approveMutation.isPending

  const onSubmit = async (values: ApproveClaimFormValues) => {
    setServerError(null)
    try {
      const trimmedNote = values.note.trim()
      const updated = await approveMutation.mutateAsync({
        settlementAmount: values.settlementAmount.trim(),
        note: trimmedNote !== '' ? trimmedNote : undefined,
      })
      toast.success(`Claim ${updated.claimReference} approved.`)
      onClose()
      onApproved?.(updated)
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setServerError(problem.detail)
      toast.error(problem.detail)
      if (problem.errors) {
        for (const fieldErr of problem.errors) {
          if (
            fieldErr.field === 'settlementAmount' ||
            fieldErr.field === 'note'
          ) {
            setError(fieldErr.field, {
              type: 'server',
              message: fieldErr.message,
            })
          }
        }
      }
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(claim.id),
      })
    }
  }

  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
      <DialogHeader>
        <DialogTitle>Approve Claim {claim.claimReference}</DialogTitle>
        <DialogDescription>
          Record the approved settlement amount in {claim.currency}. Once
          approved, the decision cannot be changed.
        </DialogDescription>
      </DialogHeader>

      {showManagerOverrideNotice ? (
        <div
          role="status"
          className="flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-950"
        >
          <AlertTriangle className="mt-0.5 size-4 shrink-0 text-amber-700" />
          <p>
            <span className="font-semibold">Manager override:</span> This claim
            is currently awaiting information from the claimant. Approving it
            now will close the open information request and record you as the
            decision maker.
          </p>
        </div>
      ) : null}

      <div className="grid grid-cols-2 gap-3 rounded-lg border bg-muted/30 p-3 text-xs">
        <div>
          <p className="text-muted-foreground">Claimant</p>
          <p className="mt-0.5 font-medium text-foreground">
            {claim.claimant.name}
          </p>
        </div>
        <div>
          <p className="text-muted-foreground">
            Estimated Loss ({claim.currency})
          </p>
          <p className="mt-0.5 font-semibold text-foreground">
            <Money amount={claim.estimatedLoss} currency={claim.currency} />
          </p>
        </div>
      </div>

      {serverError ? (
        <div
          role="alert"
          className="flex items-start gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-3 text-xs text-destructive"
        >
          <AlertCircle className="mt-0.5 size-4 shrink-0" />
          <span>{serverError}</span>
        </div>
      ) : null}

      <div className="space-y-1.5">
        <Label htmlFor="approve-settlement-amount">
          Settlement Amount ({claim.currency}){' '}
          <span className="text-destructive">*</span>
        </Label>
        <Input
          id="approve-settlement-amount"
          type="text"
          inputMode="decimal"
          placeholder={`e.g. ${claim.estimatedLoss}`}
          disabled={isBusy}
          aria-invalid={Boolean(errors.settlementAmount)}
          {...register('settlementAmount')}
        />
        {errors.settlementAmount ? (
          <p className="text-xs text-destructive">
            {errors.settlementAmount.message}
          </p>
        ) : (
          <p className="text-xs text-muted-foreground">
            Enter a positive amount with up to 2 decimal places. This amount is
            preserved when the claim is settled.
          </p>
        )}
      </div>

      <div className="space-y-1.5">
        <div className="flex items-center justify-between gap-2">
          <Label htmlFor="approve-note">
            Approval Note{' '}
            <span className="font-normal text-muted-foreground">
              (optional)
            </span>
          </Label>
          <span className="text-xs text-muted-foreground tabular-nums">
            {noteValue.trim().length}/1000
          </span>
        </div>
        <Textarea
          id="approve-note"
          rows={3}
          maxLength={1000}
          placeholder="Optional assessment summary or basis for the approved amount..."
          disabled={isBusy}
          aria-invalid={Boolean(errors.note)}
          {...register('note')}
        />
        {errors.note ? (
          <p className="text-xs text-destructive">{errors.note.message}</p>
        ) : null}
      </div>

      <DialogFooter>
        <DialogClose
          render={<Button type="button" variant="outline" disabled={isBusy} />}
        >
          Cancel
        </DialogClose>
        <Button type="submit" disabled={isBusy}>
          {isBusy ? (
            <>
              <Loader2 className="size-4 animate-spin" />
              Approving...
            </>
          ) : (
            <>
              <CheckCircle2 className="size-4" />
              Approve Claim
            </>
          )}
        </Button>
      </DialogFooter>
    </form>
  )
}

export function ApproveClaimDialog({
  open,
  onOpenChange,
  claim,
  showManagerOverrideNotice = false,
  onApproved,
}: ApproveClaimDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-md">
        {open ? (
          <ApproveClaimDialogBody
            claim={claim}
            showManagerOverrideNotice={showManagerOverrideNotice}
            onClose={() => onOpenChange(false)}
            onApproved={onApproved}
          />
        ) : null}
      </DialogContent>
    </Dialog>
  )
}
