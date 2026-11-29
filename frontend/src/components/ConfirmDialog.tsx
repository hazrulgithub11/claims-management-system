import { useId, useState } from 'react'
import type { ReactNode } from 'react'
import { AlertCircle, Loader2 } from 'lucide-react'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'

interface ConfirmDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  title: string
  description?: string
  confirmLabel?: string
  cancelLabel?: string
  variant?: 'default' | 'destructive'
  isPending?: boolean
  errorMessage?: string | null
  reasonRequired?: boolean
  reasonOptional?: boolean
  reasonLabel?: string
  reasonPlaceholder?: string
  reasonMinLength?: number
  reasonMaxLength?: number
  children?: ReactNode
  onConfirm: (reason: string) => void | Promise<void>
}

interface ConfirmDialogBodyProps {
  title: string
  description?: string
  confirmLabel: string
  cancelLabel: string
  variant: 'default' | 'destructive'
  isPending: boolean
  errorMessage?: string | null
  showReason: boolean
  reasonRequired: boolean
  reasonLabel: string
  reasonPlaceholder: string
  reasonMinLength: number
  reasonMaxLength: number
  children?: ReactNode
  onConfirm: (reason: string) => void | Promise<void>
}

function ConfirmDialogBody({
  title,
  description,
  confirmLabel,
  cancelLabel,
  variant,
  isPending,
  errorMessage,
  showReason,
  reasonRequired,
  reasonLabel,
  reasonPlaceholder,
  reasonMinLength,
  reasonMaxLength,
  children,
  onConfirm,
}: ConfirmDialogBodyProps) {
  const textareaId = useId()
  const [reason, setReason] = useState('')
  const [validationError, setValidationError] = useState<string | null>(null)

  const trimmedLength = reason.trim().length

  const handleConfirmClick = () => {
    const trimmed = reason.trim()
    if (reasonRequired) {
      if (trimmed.length === 0) {
        setValidationError(`${reasonLabel} is required.`)
        return
      }
      if (trimmed.length < reasonMinLength) {
        setValidationError(
          `${reasonLabel} must be at least ${reasonMinLength} characters.`,
        )
        return
      }
    }
    if (trimmed.length > reasonMaxLength) {
      setValidationError(
        `${reasonLabel} must be at most ${reasonMaxLength} characters.`,
      )
      return
    }
    setValidationError(null)
    void onConfirm(trimmed)
  }

  return (
    <>
      <AlertDialogHeader>
        <AlertDialogTitle>{title}</AlertDialogTitle>
        {description ? (
          <AlertDialogDescription>{description}</AlertDialogDescription>
        ) : null}
      </AlertDialogHeader>

      {errorMessage ? (
        <div
          role="alert"
          className="flex items-start gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive"
        >
          <AlertCircle className="mt-0.5 size-4 shrink-0" />
          <span>{errorMessage}</span>
        </div>
      ) : null}

      {children}

      {showReason ? (
        <div className="space-y-1.5">
          <div className="flex items-center justify-between gap-2">
            <Label htmlFor={textareaId}>
              {reasonLabel}
              {reasonRequired ? (
                <span className="text-destructive" aria-hidden="true">
                  *
                </span>
              ) : (
                <span className="font-normal text-muted-foreground">
                  (optional)
                </span>
              )}
            </Label>
            <span className="text-xs text-muted-foreground tabular-nums">
              {trimmedLength}/{reasonMaxLength}
            </span>
          </div>
          <Textarea
            id={textareaId}
            value={reason}
            onChange={(event) => {
              setReason(event.target.value)
              if (validationError) {
                setValidationError(null)
              }
            }}
            placeholder={reasonPlaceholder}
            rows={4}
            maxLength={reasonMaxLength}
            disabled={isPending}
            aria-invalid={Boolean(validationError)}
          />
          {validationError ? (
            <p className="text-xs text-destructive">{validationError}</p>
          ) : reasonRequired ? (
            <p className="text-xs text-muted-foreground">
              Minimum {reasonMinLength} characters.
            </p>
          ) : null}
        </div>
      ) : null}

      <AlertDialogFooter>
        <AlertDialogCancel disabled={isPending}>
          {cancelLabel}
        </AlertDialogCancel>
        <AlertDialogAction
          variant={variant}
          disabled={isPending}
          onClick={handleConfirmClick}
        >
          {isPending ? (
            <>
              <Loader2 className="size-4 animate-spin" />
              Processing...
            </>
          ) : (
            confirmLabel
          )}
        </AlertDialogAction>
      </AlertDialogFooter>
    </>
  )
}

export function ConfirmDialog({
  open,
  onOpenChange,
  title,
  description,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  variant = 'default',
  isPending = false,
  errorMessage,
  reasonRequired = false,
  reasonOptional = false,
  reasonLabel = 'Reason',
  reasonPlaceholder = 'Provide a clear reason...',
  reasonMinLength = 5,
  reasonMaxLength = 1000,
  children,
  onConfirm,
}: ConfirmDialogProps) {
  const showReason = reasonRequired || reasonOptional

  return (
    <AlertDialog
      open={open}
      onOpenChange={(nextOpen) => {
        if (!isPending) {
          onOpenChange(nextOpen)
        }
      }}
    >
      <AlertDialogContent className={showReason ? 'sm:max-w-md' : undefined}>
        {open ? (
          <ConfirmDialogBody
            title={title}
            description={description}
            confirmLabel={confirmLabel}
            cancelLabel={cancelLabel}
            variant={variant}
            isPending={isPending}
            errorMessage={errorMessage}
            showReason={showReason}
            reasonRequired={reasonRequired}
            reasonLabel={reasonLabel}
            reasonPlaceholder={reasonPlaceholder}
            reasonMinLength={reasonMinLength}
            reasonMaxLength={reasonMaxLength}
            onConfirm={onConfirm}
          >
            {children}
          </ConfirmDialogBody>
        ) : null}
      </AlertDialogContent>
    </AlertDialog>
  )
}
