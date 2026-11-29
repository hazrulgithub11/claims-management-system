import { useState } from 'react'
import {
  Download,
  FileImage,
  FileText,
  Loader2,
  Paperclip,
} from 'lucide-react'
import { toast } from 'sonner'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { downloadDocument } from '@/features/documents/api'
import type { ClaimDocument } from '@/features/documents/types'
import {
  formatDocumentMimeLabel,
  formatFileSize,
} from '@/features/documents/validation'
import { parseProblem } from '@/lib/api'
import { formatDateTime } from '@/lib/format'

interface DocumentListProps {
  claimId: number
  documents?: readonly ClaimDocument[]
  isPending?: boolean
  isError?: boolean
  error?: unknown
  onRetry?: () => void
  emptyDescription?: string
}

export function DocumentList({
  claimId,
  documents,
  isPending = false,
  isError = false,
  error,
  onRetry,
  emptyDescription = 'No supporting documents have been uploaded for this claim yet.',
}: DocumentListProps) {
  const [downloadingId, setDownloadingId] = useState<number | null>(null)

  const handleDownload = async (doc: ClaimDocument) => {
    setDownloadingId(doc.id)
    try {
      await downloadDocument(claimId, doc.id, doc.fileName)
    } catch (downloadError: unknown) {
      const problem = parseProblem(downloadError)
      toast.error(problem.detail)
    } finally {
      setDownloadingId((current) => (current === doc.id ? null : current))
    }
  }

  if (isPending) {
    return (
      <div className="space-y-2.5">
        {Array.from({ length: 2 }).map((_, index) => (
          <Skeleton key={index} className="h-14 w-full rounded-lg" />
        ))}
      </div>
    )
  }

  if (isError) {
    return <ErrorState error={error} onRetry={onRetry} />
  }

  if (!documents || documents.length === 0) {
    return (
      <EmptyState
        icon={Paperclip}
        title="No documents uploaded"
        description={emptyDescription}
        className="py-8"
      />
    )
  }

  return (
    <ul className="divide-y rounded-lg border bg-background">
      {documents.map((doc) => {
        const isImage = doc.fileType.toLowerCase().startsWith('image/')
        const Icon = isImage ? FileImage : FileText
        const isDownloading = downloadingId === doc.id

        return (
          <li
            key={doc.id}
            className="flex flex-col justify-between gap-3 px-4 py-3 sm:flex-row sm:items-center"
          >
            <div className="flex min-w-0 items-start gap-3">
              <div className="mt-0.5 flex size-9 shrink-0 items-center justify-center rounded-md border bg-muted/40 text-muted-foreground">
                <Icon className="size-4" />
              </div>
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <p
                    className="truncate text-sm font-medium text-foreground"
                    title={doc.fileName}
                  >
                    {doc.fileName}
                  </p>
                  <Badge variant="secondary" className="text-[11px]">
                    {formatDocumentMimeLabel(doc.fileType)}
                  </Badge>
                  {doc.informationRequestId !== null ? (
                    <Badge variant="outline" className="text-[11px]">
                      Info response
                    </Badge>
                  ) : null}
                </div>
                <p className="text-xs text-muted-foreground">
                  <span className="tabular-nums">
                    {formatFileSize(doc.sizeBytes)}
                  </span>{' '}
                  · Uploaded by {doc.uploadedBy.name} on{' '}
                  <span className="tabular-nums">
                    {formatDateTime(doc.uploadedAt)}
                  </span>
                </p>
              </div>
            </div>

            <Button
              type="button"
              variant="outline"
              size="sm"
              className="shrink-0"
              disabled={isDownloading}
              onClick={() => {
                void handleDownload(doc)
              }}
            >
              {isDownloading ? (
                <>
                  <Loader2 className="size-3.5 animate-spin" />
                  Downloading...
                </>
              ) : (
                <>
                  <Download className="size-3.5" />
                  Download
                </>
              )}
            </Button>
          </li>
        )
      })}
    </ul>
  )
}
