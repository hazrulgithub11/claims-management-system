import { useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import {
  AlertCircle,
  Download,
  FileText,
  Loader2,
  MessageSquare,
  Paperclip,
  Send,
  Upload,
  X,
} from 'lucide-react'
import { toast } from 'sonner'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { Skeleton } from '@/components/ui/skeleton'
import { Textarea } from '@/components/ui/textarea'
import { claimKeys, useRespondInformation } from '@/features/claims/queries'
import { respondInfoSchema } from '@/features/claims/schemas'
import type { RespondInfoFormValues } from '@/features/claims/schemas'
import type {
  AllowedAction,
  InformationRequest,
  InformationRequestStatus,
  OpenInformationRequestSummary,
} from '@/features/claims/types'
import { downloadDocument, uploadDocument } from '@/features/documents/api'
import { documentKeys } from '@/features/documents/queries'
import type { ClaimDocument } from '@/features/documents/types'
import {
  DOCUMENT_ACCEPT_ATTR,
  formatFileSize,
  MAX_DOCUMENTS_PER_CLAIM,
  validateDocumentFile,
} from '@/features/documents/validation'
import {
  isConflictError,
  isForbiddenOrNotFoundError,
  parseProblem,
} from '@/lib/api'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

const REQUEST_STATUS_STYLES: Record<
  InformationRequestStatus,
  { label: string; className: string }
> = {
  OPEN: {
    label: 'Open',
    className: 'border-orange-200 bg-orange-50 text-orange-800',
  },
  RESPONDED: {
    label: 'Responded',
    className: 'border-emerald-200 bg-emerald-50 text-emerald-800',
  },
  CLOSED: {
    label: 'Closed',
    className: 'border-slate-200 bg-slate-100 text-slate-700',
  },
}

interface InformationRequestsSectionProps {
  claimId: number
  allowedActions: readonly AllowedAction[]
  openInformationRequest?: OpenInformationRequestSummary | null
  requests?: readonly InformationRequest[]
  existingDocuments?: readonly ClaimDocument[]
  isPending?: boolean
  isError?: boolean
  error?: unknown
  onRetry?: () => void
  mode?: 'all' | 'open-only' | 'history-only'
}

export function InformationRequestsSection({
  claimId,
  allowedActions,
  openInformationRequest,
  requests,
  existingDocuments = [],
  isPending = false,
  isError = false,
  error,
  onRetry,
  mode = 'all',
}: InformationRequestsSectionProps) {
  const queryClient = useQueryClient()
  const fileInputRef = useRef<HTMLInputElement | null>(null)
  const respondMutation = useRespondInformation(claimId)

  const [newFiles, setNewFiles] = useState<File[]>([])
  const [selectedExistingDocIds, setSelectedExistingDocIds] = useState<number[]>(
    [],
  )
  const [fileError, setFileError] = useState<string | null>(null)
  const [serverError, setServerError] = useState<string | null>(null)
  const [submitProgress, setSubmitProgress] = useState<string | null>(null)
  const [downloadingDocId, setDownloadingDocId] = useState<number | null>(null)

  const {
    register,
    control,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<RespondInfoFormValues>({
    resolver: zodResolver(respondInfoSchema),
    defaultValues: {
      message: '',
    },
  })

  const messageValue = useWatch({ control, name: 'message' })

  const canRespond = allowedActions.includes('RESPOND_INFORMATION')
  const openRequestFromList = (requests ?? []).find(
    (req) => req.status === 'OPEN',
  )
  const activeOpenRequest = openRequestFromList ?? openInformationRequest ?? null

  const unlinkedDocuments = existingDocuments.filter(
    (doc) => doc.informationRequestId === null,
  )
  const totalCurrentDocs = existingDocuments.length
  const remainingDocSlots = Math.max(
    0,
    MAX_DOCUMENTS_PER_CLAIM - totalCurrentDocs,
  )
  const isBusy =
    isSubmitting || respondMutation.isPending || submitProgress !== null

  const handleFilesSelected = (fileList: FileList | null) => {
    if (!fileList || fileList.length === 0) {
      return
    }
    setFileError(null)
    const incoming = Array.from(fileList)
    const validToAdd: File[] = []
    let firstError: string | null = null

    for (const file of incoming) {
      const validationError = validateDocumentFile(file)
      if (validationError) {
        firstError ??= validationError
        continue
      }
      if (newFiles.length + validToAdd.length >= remainingDocSlots) {
        firstError ??= `Claim document limit (${MAX_DOCUMENTS_PER_CLAIM}) reached.`
        break
      }
      if (
        selectedExistingDocIds.length + newFiles.length + validToAdd.length >=
        20
      ) {
        firstError ??= 'At most 20 documents may be linked to a response.'
        break
      }
      validToAdd.push(file)
    }

    if (validToAdd.length > 0) {
      setNewFiles((prev) => [...prev, ...validToAdd])
    }
    if (firstError) {
      setFileError(firstError)
    }
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }
  }

  const toggleExistingDocument = (docId: number) => {
    setFileError(null)
    setSelectedExistingDocIds((prev) => {
      if (prev.includes(docId)) {
        return prev.filter((id) => id !== docId)
      }
      if (prev.length + newFiles.length >= 20) {
        setFileError('At most 20 documents may be linked to a response.')
        return prev
      }
      return [...prev, docId]
    })
  }

  const onRespondSubmit = async (values: RespondInfoFormValues) => {
    setServerError(null)
    setFileError(null)

    const uploadedIds: number[] = []
    if (newFiles.length > 0) {
      for (let i = 0; i < newFiles.length; i += 1) {
        setSubmitProgress(
          `Uploading file ${i + 1} of ${newFiles.length}...`,
        )
        try {
          const uploaded = await uploadDocument(claimId, newFiles[i])
          uploadedIds.push(uploaded.id)
        } catch (uploadError: unknown) {
          const problem = parseProblem(uploadError)
          setSubmitProgress(null)
          const errorDetail = `Failed to upload "${newFiles[i].name}": ${problem.detail}`
          setServerError(errorDetail)
          toast.error(errorDetail)
          if (uploadedIds.length > 0) {
            setSelectedExistingDocIds((prev) => [
              ...new Set([...prev, ...uploadedIds]),
            ])
            setNewFiles((prev) => prev.slice(i))
          }
          if (
            uploadedIds.length > 0 ||
            isConflictError(uploadError) ||
            isForbiddenOrNotFoundError(uploadError)
          ) {
            void queryClient.invalidateQueries({
              queryKey: documentKeys.list(claimId),
            })
            void queryClient.invalidateQueries({
              queryKey: claimKeys.detail(claimId),
            })
            void queryClient.invalidateQueries({
              queryKey: claimKeys.infoRequests(claimId),
            })
            void queryClient.invalidateQueries({
              queryKey: claimKeys.timeline(claimId),
            })
            void queryClient.invalidateQueries({ queryKey: claimKeys.lists() })
          }
          return
        }
      }
    }

    const linkedIds = Array.from(
      new Set([...selectedExistingDocIds, ...uploadedIds]),
    )

    setSubmitProgress('Sending response...')
    try {
      await respondMutation.mutateAsync({
        message: values.message.trim(),
        documentIds: linkedIds.length > 0 ? linkedIds : undefined,
      })
      reset()
      setNewFiles([])
      setSelectedExistingDocIds([])
      setSubmitProgress(null)
      toast.success('Response submitted. Your claim is back under review.')
    } catch (respondError: unknown) {
      setSubmitProgress(null)
      const problem = parseProblem(respondError)
      setServerError(problem.detail)
      toast.error(problem.detail)
      if (uploadedIds.length > 0) {
        setSelectedExistingDocIds((prev) => [
          ...new Set([...prev, ...uploadedIds]),
        ])
        setNewFiles([])
        void queryClient.invalidateQueries({
          queryKey: documentKeys.list(claimId),
        })
      }
      if (problem.errors) {
        for (const fieldErr of problem.errors) {
          if (fieldErr.field === 'message') {
            setError('message', {
              type: 'server',
              message: fieldErr.message,
            })
          }
        }
      }
    }
  }

  const handleAttachmentDownload = async (docId: number, fileName: string) => {
    setDownloadingDocId(docId)
    try {
      await downloadDocument(claimId, docId, fileName)
    } catch (downloadError: unknown) {
      toast.error(parseProblem(downloadError).detail)
    } finally {
      setDownloadingDocId((current) => (current === docId ? null : current))
    }
  }

  const showOpenActionCard =
    mode !== 'history-only' && canRespond && activeOpenRequest !== null

  const historyRequests =
    mode === 'history-only' && canRespond
      ? (requests ?? []).filter((req) => req.status !== 'OPEN')
      : (requests ?? [])

  const showHistorySection = mode !== 'open-only'

  if (mode === 'open-only' && !showOpenActionCard) {
    return null
  }

  return (
    <div className="space-y-6">
      {showOpenActionCard && activeOpenRequest ? (
        <Card className="border-orange-200 bg-orange-50/50 ring-orange-200/80">
          <CardHeader>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <AlertCircle className="size-4 text-orange-700" />
                <CardTitle className="text-orange-950">
                  Additional Information Requested
                </CardTitle>
              </div>
              <Badge
                variant="outline"
                className="border-orange-300 bg-orange-100/80 text-orange-900"
              >
                Action Needed
              </Badge>
            </div>
            <CardDescription className="text-orange-900/80">
              Requested by{' '}
              {activeOpenRequest.requestedBy?.name ?? 'Claims officer'} on{' '}
              {formatDateTime(activeOpenRequest.requestedAt)}
            </CardDescription>
          </CardHeader>

          <CardContent className="space-y-4">
            <div className="rounded-lg border border-orange-200/80 bg-background p-3.5 text-sm whitespace-pre-wrap text-foreground">
              {activeOpenRequest.requestMessage}
            </div>

            <form
              onSubmit={handleSubmit(onRespondSubmit)}
              noValidate
              className="space-y-4 rounded-lg border bg-background p-4"
            >
              {serverError ? (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/5 p-3 text-xs text-destructive"
                >
                  <AlertCircle className="mt-0.5 size-4 shrink-0" />
                  <span>{serverError}</span>
                </div>
              ) : null}

              <div className="space-y-1.5">
                <div className="flex items-center justify-between gap-2">
                  <Label htmlFor="info-response-message">
                    Your response <span className="text-destructive">*</span>
                  </Label>
                  <span className="text-xs text-muted-foreground tabular-nums">
                    {messageValue.trim().length} / 4000
                  </span>
                </div>
                <Textarea
                  id="info-response-message"
                  rows={4}
                  maxLength={4000}
                  placeholder="Provide the requested details and reference any supporting documents..."
                  disabled={isBusy}
                  aria-invalid={Boolean(errors.message)}
                  {...register('message')}
                />
                {errors.message ? (
                  <p className="text-xs text-destructive">
                    {errors.message.message}
                  </p>
                ) : null}
              </div>

              {/* Optional document uploads + linking */}
              <div className="space-y-3 rounded-lg border bg-muted/20 p-3.5">
                <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <p className="flex items-center gap-1.5 text-xs font-medium text-foreground">
                      <Paperclip className="size-3.5 text-muted-foreground" />
                      Attach supporting documents (optional)
                    </p>
                    <p className="text-xs text-muted-foreground">
                      Upload new files (PDF, JPEG, PNG ≤ 10 MB) or link
                      existing claim documents to this response.
                    </p>
                  </div>
                  <Button
                    type="button"
                    variant="outline"
                    size="xs"
                    disabled={isBusy || remainingDocSlots === 0}
                    onClick={() => fileInputRef.current?.click()}
                  >
                    <Upload className="size-3" />
                    Add files
                  </Button>
                  <input
                    ref={fileInputRef}
                    type="file"
                    multiple
                    accept={DOCUMENT_ACCEPT_ATTR}
                    className="hidden"
                    aria-label="Attach documents to information response"
                    onChange={(event) =>
                      handleFilesSelected(event.target.files)
                    }
                  />
                </div>

                {fileError ? (
                  <p className="text-xs text-destructive">{fileError}</p>
                ) : null}

                {newFiles.length > 0 ? (
                  <div className="space-y-1.5">
                    <p className="text-[11px] font-medium text-muted-foreground uppercase">
                      New files to upload & link
                    </p>
                    <ul className="space-y-1">
                      {newFiles.map((file, index) => (
                        <li
                          key={`${file.name}-${file.size}-${index}`}
                          className="flex items-center justify-between gap-2 rounded-md border bg-background px-2.5 py-1.5 text-xs"
                        >
                          <span className="flex min-w-0 items-center gap-1.5">
                            <FileText className="size-3.5 shrink-0 text-muted-foreground" />
                            <span className="truncate font-medium">
                              {file.name}
                            </span>
                            <span className="shrink-0 text-muted-foreground tabular-nums">
                              ({formatFileSize(file.size)})
                            </span>
                          </span>
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-xs"
                            disabled={isBusy}
                            aria-label={`Remove ${file.name}`}
                            onClick={() =>
                              setNewFiles((prev) =>
                                prev.filter((_, idx) => idx !== index),
                              )
                            }
                          >
                            <X className="size-3" />
                          </Button>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}

                {unlinkedDocuments.length > 0 ? (
                  <div className="space-y-1.5">
                    <p className="text-[11px] font-medium text-muted-foreground uppercase">
                      Link existing claim documents
                    </p>
                    <div className="flex flex-wrap gap-1.5">
                      {unlinkedDocuments.map((doc) => {
                        const checked = selectedExistingDocIds.includes(doc.id)
                        return (
                          <button
                            key={doc.id}
                            type="button"
                            disabled={isBusy}
                            onClick={() => toggleExistingDocument(doc.id)}
                            className={cn(
                              'inline-flex items-center gap-1.5 rounded-md border px-2.5 py-1 text-xs transition-colors',
                              checked
                                ? 'border-foreground bg-secondary font-medium text-foreground'
                                : 'border-border bg-background text-muted-foreground hover:bg-muted/50 hover:text-foreground',
                            )}
                          >
                            <Paperclip className="size-3" />
                            <span className="max-w-44 truncate">
                              {doc.fileName}
                            </span>
                          </button>
                        )
                      })}
                    </div>
                  </div>
                ) : null}
              </div>

              <div className="flex justify-end">
                <Button type="submit" disabled={isBusy}>
                  {isBusy ? (
                    <>
                      <Loader2 className="size-4 animate-spin" />
                      {submitProgress ?? 'Submitting...'}
                    </>
                  ) : (
                    <>
                      <Send className="size-4" />
                      Submit Response
                    </>
                  )}
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      ) : null}

      {showHistorySection ? (
        <Card>
          <CardHeader>
            <CardTitle>Information Requests</CardTitle>
            <CardDescription>
              History of follow-up requests and responses on this claim.
            </CardDescription>
          </CardHeader>
          <CardContent>
            {isPending ? (
              <div className="space-y-3">
                <Skeleton className="h-20 w-full rounded-lg" />
              </div>
            ) : isError ? (
              <ErrorState error={error} onRetry={onRetry} />
            ) : historyRequests.length === 0 ? (
              <EmptyState
                icon={MessageSquare}
                title="No past information requests"
                description={
                  activeOpenRequest !== null
                    ? 'Your open request is shown above. Completed requests and responses will appear here.'
                    : 'No additional information has been requested for this claim.'
                }
                className="py-8"
              />
            ) : (
              <div className="space-y-4">
                {historyRequests.map((req) => {
                  const statusStyle = REQUEST_STATUS_STYLES[req.status]
                  return (
                    <div
                      key={req.id}
                      className="space-y-3 rounded-lg border bg-background p-4"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <p className="text-xs font-medium text-muted-foreground">
                          Requested by{' '}
                          <span className="text-foreground">
                            {req.requestedBy?.name ?? 'Claims officer'}
                          </span>{' '}
                          on{' '}
                          <span className="tabular-nums">
                            {formatDateTime(req.requestedAt)}
                          </span>
                        </p>
                        <Badge
                          variant="outline"
                          className={cn(
                            'rounded-full text-[11px]',
                            statusStyle.className,
                          )}
                        >
                          {statusStyle.label}
                        </Badge>
                      </div>

                      <div className="rounded-md border bg-muted/25 p-3 text-sm whitespace-pre-wrap text-foreground">
                        {req.requestMessage}
                      </div>

                      {req.responseMessage ? (
                        <div className="space-y-1.5 border-l-2 border-foreground/20 pl-3.5">
                          <p className="text-xs font-medium text-muted-foreground">
                            Response
                            {req.respondedAt ? (
                              <>
                                {' '}
                                ·{' '}
                                <span className="tabular-nums">
                                  {formatDateTime(req.respondedAt)}
                                </span>
                              </>
                            ) : null}
                          </p>
                          <p className="whitespace-pre-wrap text-sm text-foreground">
                            {req.responseMessage}
                          </p>
                        </div>
                      ) : req.status === 'CLOSED' ? (
                        <p className="text-xs text-muted-foreground italic">
                          Request closed when a final decision was recorded.
                        </p>
                      ) : null}

                      {req.documents.length > 0 ? (
                        <div className="flex flex-wrap items-center gap-1.5 pt-1">
                          {req.documents.map((doc) => {
                            const isDownloading = downloadingDocId === doc.id
                            return (
                              <Button
                                key={doc.id}
                                type="button"
                                variant="outline"
                                size="xs"
                                disabled={isDownloading}
                                onClick={() => {
                                  void handleAttachmentDownload(
                                    doc.id,
                                    doc.fileName,
                                  )
                                }}
                              >
                                {isDownloading ? (
                                  <Loader2 className="size-3 animate-spin" />
                                ) : (
                                  <Download className="size-3" />
                                )}
                                <span className="max-w-44 truncate">
                                  {doc.fileName}
                                </span>
                              </Button>
                            )
                          })}
                        </div>
                      ) : null}
                    </div>
                  )
                })}
              </div>
            )}
          </CardContent>
        </Card>
      ) : null}
    </div>
  )
}
