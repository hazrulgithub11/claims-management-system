import { useRef, useState } from 'react'
import { AlertCircle, Loader2, Upload } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import type { AllowedAction } from '@/features/claims/types'
import { useUploadDocument } from '@/features/documents/queries'
import {
  DOCUMENT_ACCEPT_ATTR,
  MAX_DOCUMENTS_PER_CLAIM,
  validateDocumentFile,
} from '@/features/documents/validation'
import { parseProblem } from '@/lib/api'

interface DocumentUploadCardProps {
  claimId: number
  allowedActions: readonly AllowedAction[]
  currentDocumentCount?: number
}

export function DocumentUploadCard({
  claimId,
  allowedActions,
  currentDocumentCount = 0,
}: DocumentUploadCardProps) {
  const fileInputRef = useRef<HTMLInputElement | null>(null)
  const uploadMutation = useUploadDocument(claimId)

  const [uploadError, setUploadError] = useState<string | null>(null)
  const [uploadProgress, setUploadProgress] = useState<string | null>(null)

  if (!allowedActions.includes('UPLOAD_DOCUMENT')) {
    return null
  }

  const remainingSlots = Math.max(
    0,
    MAX_DOCUMENTS_PER_CLAIM - currentDocumentCount,
  )
  const isLimitReached = remainingSlots === 0
  const isUploading = uploadProgress !== null || uploadMutation.isPending

  const handleFileChange = async (fileList: FileList | null) => {
    if (!fileList || fileList.length === 0) {
      return
    }

    setUploadError(null)
    const files = Array.from(fileList)

    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }

    if (files.length > remainingSlots) {
      setUploadError(
        `You can upload at most ${remainingSlots} more ${remainingSlots === 1 ? 'document' : 'documents'} (limit is ${MAX_DOCUMENTS_PER_CLAIM} per claim).`,
      )
      return
    }

    for (const file of files) {
      const validationMessage = validateDocumentFile(file)
      if (validationMessage) {
        setUploadError(validationMessage)
        return
      }
    }

    let uploadedCount = 0
    for (let i = 0; i < files.length; i += 1) {
      setUploadProgress(
        files.length === 1
          ? `Uploading ${files[i].name}...`
          : `Uploading ${i + 1} of ${files.length}...`,
      )
      try {
        await uploadMutation.mutateAsync(files[i])
        uploadedCount += 1
      } catch (error: unknown) {
        const problem = parseProblem(error)
        setUploadError(problem.detail)
        toast.error(problem.detail)
        break
      }
    }

    setUploadProgress(null)

    if (uploadedCount > 0) {
      toast.success(
        uploadedCount === 1
          ? 'Document uploaded.'
          : `${uploadedCount} documents uploaded.`,
      )
    }
  }

  return (
    <div className="space-y-3 rounded-lg border border-dashed bg-muted/20 p-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="space-y-0.5">
          <p className="text-sm font-medium text-foreground">
            Upload supporting documents
          </p>
          <p className="text-xs text-muted-foreground">
            PDF, JPEG, or PNG up to 10 MB per file.{' '}
            <span className="tabular-nums">
              {currentDocumentCount} / {MAX_DOCUMENTS_PER_CLAIM}
            </span>{' '}
            uploaded.
          </p>
        </div>

        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={isUploading || isLimitReached}
          onClick={() => fileInputRef.current?.click()}
        >
          {isUploading ? (
            <>
              <Loader2 className="size-3.5 animate-spin" />
              {uploadProgress ?? 'Uploading...'}
            </>
          ) : (
            <>
              <Upload className="size-3.5" />
              {isLimitReached ? 'Limit reached' : 'Upload file'}
            </>
          )}
        </Button>

        <input
          ref={fileInputRef}
          type="file"
          multiple
          accept={DOCUMENT_ACCEPT_ATTR}
          className="hidden"
          aria-label="Upload supporting documents"
          onChange={(event) => {
            void handleFileChange(event.target.files)
          }}
        />
      </div>

      {uploadError ? (
        <div
          role="alert"
          className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/5 px-3 py-2 text-xs text-destructive"
        >
          <AlertCircle className="mt-0.5 size-3.5 shrink-0" />
          <span>{uploadError}</span>
        </div>
      ) : null}
    </div>
  )
}
