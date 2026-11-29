import { useId, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, ArrowLeftRight, Loader2 } from 'lucide-react'
import { toast } from 'sonner'
import { ErrorState } from '@/components/ErrorState'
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
import { Label } from '@/components/ui/label'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { Textarea } from '@/components/ui/textarea'
import {
  useOfficers,
  useReassignClaim,
} from '@/features/assignments/queries'
import { claimKeys } from '@/features/claims/queries'
import type { ClaimDetail } from '@/features/claims/types'
import { parseProblem } from '@/lib/api'

interface ReassignClaimDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  claim: ClaimDetail
  onReassigned?: (updated: ClaimDetail) => void
}

interface ReassignClaimDialogBodyProps {
  claim: ClaimDetail
  onClose: () => void
  onReassigned?: (updated: ClaimDetail) => void
}

function ReassignClaimDialogBody({
  claim,
  onClose,
  onReassigned,
}: ReassignClaimDialogBodyProps) {
  const queryClient = useQueryClient()
  const officerSelectId = useId()
  const reasonId = useId()

  const officersQuery = useOfficers({ enabled: true })
  const reassignMutation = useReassignClaim(claim.id)

  const [selectedOfficerId, setSelectedOfficerId] = useState<string>('')
  const [reason, setReason] = useState('')
  const [officerError, setOfficerError] = useState<string | null>(null)
  const [reasonError, setReasonError] = useState<string | null>(null)
  const [serverError, setServerError] = useState<string | null>(null)

  const currentOfficerId = claim.currentOfficer?.id ?? null
  const candidateOfficers = (officersQuery.data ?? []).filter(
    (officer) => officer.id !== currentOfficerId,
  )

  const selectedOfficer = candidateOfficers.find(
    (officer) => String(officer.id) === selectedOfficerId,
  )
  const selectedOfficerLabel = selectedOfficer
    ? `${selectedOfficer.name} (${selectedOfficer.activeClaims} active)`
    : 'Select target officer'

  const trimmedReason = reason.trim()
  const isBusy = reassignMutation.isPending

  const handleSubmit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setOfficerError(null)
    setReasonError(null)
    setServerError(null)

    let hasError = false
    const parsedOfficerId = Number(selectedOfficerId)
    if (
      selectedOfficerId === '' ||
      !Number.isInteger(parsedOfficerId) ||
      parsedOfficerId <= 0
    ) {
      setOfficerError('Please select a target claims officer.')
      hasError = true
    }

    if (trimmedReason.length === 0) {
      setReasonError('Reassignment reason is required.')
      hasError = true
    } else if (trimmedReason.length < 5) {
      setReasonError('Reassignment reason must be at least 5 characters.')
      hasError = true
    } else if (trimmedReason.length > 1000) {
      setReasonError('Reassignment reason must be at most 1000 characters.')
      hasError = true
    }

    if (hasError) {
      return
    }

    try {
      const updated = await reassignMutation.mutateAsync({
        officerId: parsedOfficerId,
        reason: trimmedReason,
      })
      toast.success(
        `Claim ${updated.claimReference} reassigned to ${updated.currentOfficer?.name ?? 'selected officer'}.`,
      )
      onClose()
      onReassigned?.(updated)
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setServerError(problem.detail)
      toast.error(problem.detail)
      if (problem.errors) {
        for (const fieldErr of problem.errors) {
          if (fieldErr.field === 'officerId') {
            setOfficerError(fieldErr.message)
          } else if (fieldErr.field === 'reason') {
            setReasonError(fieldErr.message)
          }
        }
      }
      void queryClient.invalidateQueries({
        queryKey: claimKeys.detail(claim.id),
      })
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      <DialogHeader>
        <DialogTitle>Reassign Claim {claim.claimReference}</DialogTitle>
        <DialogDescription>
          Transfer this claim to another active claims officer. The claim status
          remains unchanged and full assignment history is preserved.
        </DialogDescription>
      </DialogHeader>

      <div className="rounded-lg border bg-muted/30 p-3 text-xs">
        <p className="text-muted-foreground">Currently Assigned Officer</p>
        <p className="mt-0.5 font-medium text-foreground">
          {claim.currentOfficer?.name ?? 'Unassigned'}
        </p>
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
        <Label htmlFor={officerSelectId}>
          New Officer <span className="text-destructive">*</span>
        </Label>
        {officersQuery.isPending ? (
          <Skeleton className="h-9 w-full" />
        ) : officersQuery.isError ? (
          <ErrorState
            error={officersQuery.error}
            title="Unable to load active officers"
            onRetry={() => {
              void officersQuery.refetch()
            }}
          />
        ) : candidateOfficers.length === 0 ? (
          <p className="rounded-md border bg-muted/30 px-3 py-2 text-xs text-muted-foreground">
            No other active officers are available to reassign this claim to.
          </p>
        ) : (
          <Select
            value={selectedOfficerId}
            onValueChange={(value) => {
              if (value) {
                setSelectedOfficerId(value)
                setOfficerError(null)
              }
            }}
            disabled={isBusy}
          >
            <SelectTrigger
              id={officerSelectId}
              className="w-full"
              aria-invalid={Boolean(officerError)}
            >
              <SelectValue>{selectedOfficerLabel}</SelectValue>
            </SelectTrigger>
            <SelectContent>
              {candidateOfficers.map((officer) => (
                <SelectItem key={officer.id} value={String(officer.id)}>
                  {officer.name} ({officer.activeClaims} active)
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        )}
        {officerError ? (
          <p className="text-xs text-destructive">{officerError}</p>
        ) : null}
      </div>

      <div className="space-y-1.5">
        <div className="flex items-center justify-between gap-2">
          <Label htmlFor={reasonId}>
            Reassignment reason <span className="text-destructive">*</span>
          </Label>
          <span className="text-xs text-muted-foreground tabular-nums">
            {trimmedReason.length}/1000
          </span>
        </div>
        <Textarea
          id={reasonId}
          value={reason}
          onChange={(event) => {
            setReason(event.target.value)
            if (reasonError) {
              setReasonError(null)
            }
          }}
          rows={4}
          maxLength={1000}
          placeholder="Explain why this claim is being reassigned (e.g. balancing workload, officer on leave)..."
          disabled={isBusy}
          aria-invalid={Boolean(reasonError)}
        />
        {reasonError ? (
          <p className="text-xs text-destructive">{reasonError}</p>
        ) : (
          <p className="text-xs text-muted-foreground">
            Minimum 5 characters. Recorded in assignment history and audit log.
          </p>
        )}
      </div>

      <DialogFooter>
        <DialogClose
          render={<Button type="button" variant="outline" disabled={isBusy} />}
        >
          Cancel
        </DialogClose>
        <Button
          type="submit"
          disabled={
            isBusy ||
            officersQuery.isPending ||
            officersQuery.isError ||
            candidateOfficers.length === 0
          }
        >
          {isBusy ? (
            <>
              <Loader2 className="size-4 animate-spin" />
              Reassigning...
            </>
          ) : (
            <>
              <ArrowLeftRight className="size-4" />
              Confirm Reassignment
            </>
          )}
        </Button>
      </DialogFooter>
    </form>
  )
}

export function ReassignClaimDialog({
  open,
  onOpenChange,
  claim,
  onReassigned,
}: ReassignClaimDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-md">
        {open ? (
          <ReassignClaimDialogBody
            claim={claim}
            onClose={() => onOpenChange(false)}
            onReassigned={onReassigned}
          />
        ) : null}
      </DialogContent>
    </Dialog>
  )
}
