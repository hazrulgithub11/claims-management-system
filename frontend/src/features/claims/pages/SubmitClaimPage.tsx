import { useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import {
  AlertCircle,
  Car,
  FileText,
  Home,
  Loader2,
  Paperclip,
  Upload,
  X,
} from 'lucide-react'
import { toast } from 'sonner'
import { ErrorState } from '@/components/ErrorState'
import { PageHeader } from '@/components/PageHeader'
import { Badge } from '@/components/ui/badge'
import { Button, buttonVariants } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Input } from '@/components/ui/input'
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
import { claimKeys, useMarkets, useSubmitClaim } from '@/features/claims/queries'
import {
  createClaimSchema,
  getTodayUtcDateString,
} from '@/features/claims/schemas'
import type { CreateClaimFormValues } from '@/features/claims/schemas'
import { uploadDocument } from '@/features/documents/api'
import {
  DOCUMENT_ACCEPT_ATTR,
  formatFileSize,
  MAX_DOCUMENTS_PER_CLAIM,
  validateDocumentFile,
} from '@/features/documents/validation'
import { parseProblem } from '@/lib/api'
import { cn } from '@/lib/utils'

const VALID_SERVER_FIELDS = new Set<keyof CreateClaimFormValues>([
  'claimType',
  'market',
  'incidentDate',
  'estimatedLoss',
  'incidentDescription',
])

export function SubmitClaimPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const fileInputRef = useRef<HTMLInputElement | null>(null)

  const marketsQuery = useMarkets()
  const submitClaimMutation = useSubmitClaim()

  const [selectedFiles, setSelectedFiles] = useState<File[]>([])
  const [fileError, setFileError] = useState<string | null>(null)
  const [serverError, setServerError] = useState<string | null>(null)
  const [uploadingStatus, setUploadingStatus] = useState<string | null>(null)

  const todayUtc = getTodayUtcDateString()

  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<CreateClaimFormValues>({
    resolver: zodResolver(createClaimSchema),
    defaultValues: {
      claimType: 'MOTOR',
      market: '',
      incidentDate: '',
      estimatedLoss: '',
      incidentDescription: '',
    },
  })

  const selectedMarketCode = useWatch({ control, name: 'market' })
  const descriptionValue = useWatch({ control, name: 'incidentDescription' })
  const selectedMarket = (marketsQuery.data ?? []).find(
    (m) => m.code === selectedMarketCode,
  )

  const isBusy = isSubmitting || submitClaimMutation.isPending || uploadingStatus !== null

  const handleFilesAdded = (fileList: FileList | null) => {
    if (!fileList || fileList.length === 0) {
      return
    }
    setFileError(null)
    const incoming = Array.from(fileList)
    const validToAdd: File[] = []
    const rejectedMessages: string[] = []

    for (const file of incoming) {
      const validationMessage = validateDocumentFile(file)
      if (validationMessage) {
        rejectedMessages.push(validationMessage)
        continue
      }
      if (selectedFiles.length + validToAdd.length >= MAX_DOCUMENTS_PER_CLAIM) {
        rejectedMessages.push(
          `You can attach at most ${MAX_DOCUMENTS_PER_CLAIM} documents per claim.`,
        )
        break
      }
      validToAdd.push(file)
    }

    if (validToAdd.length > 0) {
      setSelectedFiles((prev) => [...prev, ...validToAdd])
    }
    if (rejectedMessages.length > 0) {
      setFileError(rejectedMessages[0])
    }
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }
  }

  const removeFileAt = (index: number) => {
    setSelectedFiles((prev) => prev.filter((_, idx) => idx !== index))
    setFileError(null)
  }

  const onSubmit = async (values: CreateClaimFormValues) => {
    setServerError(null)
    let createdClaimId: number
    let createdReference: string

    try {
      const created = await submitClaimMutation.mutateAsync({
        claimType: values.claimType,
        market: values.market.trim().toUpperCase(),
        incidentDate: values.incidentDate,
        estimatedLoss: values.estimatedLoss.trim(),
        incidentDescription: values.incidentDescription.trim(),
      })
      createdClaimId = created.id
      createdReference = created.claimReference
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setServerError(problem.detail)
      if (problem.errors) {
        for (const fieldErr of problem.errors) {
          const fieldName = fieldErr.field as keyof CreateClaimFormValues
          if (VALID_SERVER_FIELDS.has(fieldName)) {
            setError(fieldName, {
              type: 'server',
              message: fieldErr.message,
            })
          }
        }
      }
      return
    }

    if (selectedFiles.length === 0) {
      toast.success(`Claim ${createdReference} submitted.`)
      navigate(`/claimant/claims/${createdClaimId}`, { replace: true })
      return
    }

    let uploadedCount = 0
    let failedCount = 0
    for (let i = 0; i < selectedFiles.length; i += 1) {
      setUploadingStatus(
        `Uploading document ${i + 1} of ${selectedFiles.length}...`,
      )
      try {
        await uploadDocument(createdClaimId, selectedFiles[i])
        uploadedCount += 1
      } catch {
        failedCount += 1
      }
    }
    setUploadingStatus(null)

    await Promise.all([
      queryClient.invalidateQueries({
        queryKey: claimKeys.documents(createdClaimId),
      }),
      queryClient.invalidateQueries({
        queryKey: claimKeys.timeline(createdClaimId),
      }),
      queryClient.invalidateQueries({
        queryKey: claimKeys.detail(createdClaimId),
      }),
      queryClient.invalidateQueries({
        queryKey: claimKeys.lists(),
      }),
    ])

    if (failedCount === 0) {
      toast.success(
        `Claim ${createdReference} submitted with ${uploadedCount} ${uploadedCount === 1 ? 'document' : 'documents'}.`,
      )
    } else if (uploadedCount > 0) {
      toast.warning(
        `Claim ${createdReference} submitted, but ${failedCount} of ${selectedFiles.length} documents failed to upload. You can upload them on the claim page.`,
      )
    } else {
      toast.warning(
        `Claim ${createdReference} was created, but supporting documents could not be uploaded. You can upload them on the claim page.`,
      )
    }

    navigate(`/claimant/claims/${createdClaimId}`, { replace: true })
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="Submit a New Claim"
        description="Provide accurate details about the incident. Once submitted, your claim enters the assignment queue for assessment."
        backTo={{ label: 'Back to My Claims', to: '/claimant/claims' }}
      />

      {marketsQuery.isError ? (
        <ErrorState
          error={marketsQuery.error}
          title="Could not load markets"
          description="Available markets and currencies are required before submitting a claim."
          onRetry={() => {
            void marketsQuery.refetch()
          }}
        />
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle>Incident Details</CardTitle>
              <CardDescription>
                All fields marked with * are required. Currency is set
                automatically from the selected market.
              </CardDescription>
            </CardHeader>

            <form onSubmit={handleSubmit(onSubmit)} noValidate>
              <CardContent className="space-y-5">
                {serverError ? (
                  <div
                    role="alert"
                    className="flex items-start gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive"
                  >
                    <AlertCircle className="mt-0.5 size-4 shrink-0" />
                    <span>{serverError}</span>
                  </div>
                ) : null}

                {/* Claim Type */}
                <div className="space-y-2">
                  <Label>
                    Claim type <span className="text-destructive">*</span>
                  </Label>
                  <Controller
                    name="claimType"
                    control={control}
                    render={({ field }) => (
                      <div
                        role="radiogroup"
                        aria-label="Claim type"
                        className="grid gap-3 sm:grid-cols-2"
                      >
                        {(
                          [
                            {
                              value: 'MOTOR',
                              title: 'Motor',
                              subtitle:
                                'Vehicle collision, theft, or road incident',
                              icon: Car,
                            },
                            {
                              value: 'PROPERTY',
                              title: 'Property',
                              subtitle:
                                'Home, building, or contents damage/loss',
                              icon: Home,
                            },
                          ] as const
                        ).map((option) => {
                          const Icon = option.icon
                          const isSelected = field.value === option.value
                          return (
                            <button
                              key={option.value}
                              type="button"
                              role="radio"
                              aria-checked={isSelected}
                              disabled={isBusy}
                              onClick={() => field.onChange(option.value)}
                              className={cn(
                                'flex items-start gap-3 rounded-lg border p-3.5 text-left transition-colors focus-visible:outline-none focus-visible:ring-3 focus-visible:ring-ring/50 disabled:cursor-not-allowed disabled:opacity-50',
                                isSelected
                                  ? 'border-foreground bg-secondary/70'
                                  : 'border-border bg-background hover:bg-muted/50',
                              )}
                            >
                              <span
                                className={cn(
                                  'mt-0.5 flex size-8 shrink-0 items-center justify-center rounded-md border',
                                  isSelected
                                    ? 'border-foreground/20 bg-background text-foreground'
                                    : 'border-border bg-muted/40 text-muted-foreground',
                                )}
                              >
                                <Icon className="size-4" />
                              </span>
                              <span>
                                <span className="block text-sm font-medium text-foreground">
                                  {option.title}
                                </span>
                                <span className="block text-xs text-muted-foreground">
                                  {option.subtitle}
                                </span>
                              </span>
                            </button>
                          )
                        })}
                      </div>
                    )}
                  />
                  {errors.claimType ? (
                    <p className="text-xs text-destructive">
                      {errors.claimType.message}
                    </p>
                  ) : null}
                </div>

                {/* Market & Incident Date */}
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between gap-2">
                      <Label htmlFor="claim-market">
                        Market <span className="text-destructive">*</span>
                      </Label>
                      {selectedMarket ? (
                        <Badge
                          variant="secondary"
                          className="rounded-full text-[11px]"
                        >
                          Currency: {selectedMarket.currency}
                        </Badge>
                      ) : null}
                    </div>
                    {marketsQuery.isPending ? (
                      <Skeleton className="h-8 w-full" />
                    ) : (
                      <Controller
                        name="market"
                        control={control}
                        render={({ field }) => (
                          <Select
                            value={field.value || null}
                            onValueChange={(value) => {
                              field.onChange(value ?? '')
                            }}
                            disabled={isBusy}
                          >
                            <SelectTrigger
                              id="claim-market"
                              className="w-full"
                              aria-invalid={Boolean(errors.market)}
                            >
                              <SelectValue>
                                {selectedMarket ? (
                                  `${selectedMarket.code} (${selectedMarket.currency})`
                                ) : (
                                  <span className="text-muted-foreground">
                                    Select a market
                                  </span>
                                )}
                              </SelectValue>
                            </SelectTrigger>
                            <SelectContent>
                              {(marketsQuery.data ?? []).map((market) => (
                                <SelectItem
                                  key={market.code}
                                  value={market.code}
                                >
                                  {market.code} ({market.currency})
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        )}
                      />
                    )}
                    {errors.market ? (
                      <p className="text-xs text-destructive">
                        {errors.market.message}
                      </p>
                    ) : null}
                  </div>

                  <div className="space-y-1.5">
                    <Label htmlFor="claim-incident-date">
                      Incident date <span className="text-destructive">*</span>
                    </Label>
                    <Input
                      id="claim-incident-date"
                      type="date"
                      max={todayUtc}
                      disabled={isBusy}
                      aria-invalid={Boolean(errors.incidentDate)}
                      {...register('incidentDate')}
                    />
                    {errors.incidentDate ? (
                      <p className="text-xs text-destructive">
                        {errors.incidentDate.message}
                      </p>
                    ) : (
                      <p className="text-xs text-muted-foreground">
                        Must be today ({todayUtc} UTC) or earlier.
                      </p>
                    )}
                  </div>
                </div>

                {/* Estimated Loss */}
                <div className="space-y-1.5">
                  <Label htmlFor="claim-estimated-loss">
                    Estimated loss <span className="text-destructive">*</span>
                  </Label>
                  <div className="relative flex items-center">
                    <span className="pointer-events-none absolute left-2.5 text-xs font-medium text-muted-foreground">
                      {selectedMarket?.currency ?? 'AMT'}
                    </span>
                    <Input
                      id="claim-estimated-loss"
                      type="text"
                      inputMode="decimal"
                      placeholder="0.00"
                      className="pl-12 tabular-nums"
                      disabled={isBusy}
                      aria-invalid={Boolean(errors.estimatedLoss)}
                      {...register('estimatedLoss')}
                    />
                  </div>
                  {errors.estimatedLoss ? (
                    <p className="text-xs text-destructive">
                      {errors.estimatedLoss.message}
                    </p>
                  ) : (
                    <p className="text-xs text-muted-foreground">
                      Enter a positive amount with up to 2 decimal places (e.g.
                      4500.00).
                    </p>
                  )}
                </div>

                {/* Incident Description */}
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between gap-2">
                    <Label htmlFor="claim-description">
                      Incident description{' '}
                      <span className="text-destructive">*</span>
                    </Label>
                    <span className="text-xs text-muted-foreground tabular-nums">
                      {descriptionValue.trim().length} / 4000
                    </span>
                  </div>
                  <Textarea
                    id="claim-description"
                    rows={5}
                    maxLength={4000}
                    placeholder="Describe what happened, where it occurred, and the visible damage or loss..."
                    disabled={isBusy}
                    aria-invalid={Boolean(errors.incidentDescription)}
                    {...register('incidentDescription')}
                  />
                  {errors.incidentDescription ? (
                    <p className="text-xs text-destructive">
                      {errors.incidentDescription.message}
                    </p>
                  ) : (
                    <p className="text-xs text-muted-foreground">
                      Minimum 10 characters, maximum 4000 characters.
                    </p>
                  )}
                </div>

                {/* Optional initial supporting documents */}
                <div className="space-y-2.5 rounded-lg border bg-muted/20 p-4">
                  <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                    <div>
                      <p className="flex items-center gap-1.5 text-sm font-medium text-foreground">
                        <Paperclip className="size-4 text-muted-foreground" />
                        Supporting documents{' '}
                        <span className="font-normal text-muted-foreground">
                          (optional)
                        </span>
                      </p>
                      <p className="text-xs text-muted-foreground">
                        PDF, JPEG, or PNG up to 10 MB per file (max{' '}
                        {MAX_DOCUMENTS_PER_CLAIM} files). Uploaded immediately
                        after the claim is created.
                      </p>
                    </div>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={
                        isBusy || selectedFiles.length >= MAX_DOCUMENTS_PER_CLAIM
                      }
                      onClick={() => fileInputRef.current?.click()}
                    >
                      <Upload className="size-3.5" />
                      Add files
                    </Button>
                    <input
                      ref={fileInputRef}
                      type="file"
                      multiple
                      accept={DOCUMENT_ACCEPT_ATTR}
                      className="hidden"
                      aria-label="Select supporting documents"
                      onChange={(event) =>
                        handleFilesAdded(event.target.files)
                      }
                    />
                  </div>

                  {fileError ? (
                    <p className="text-xs text-destructive">{fileError}</p>
                  ) : null}

                  {selectedFiles.length > 0 ? (
                    <ul className="space-y-1.5 pt-1">
                      {selectedFiles.map((file, index) => (
                        <li
                          key={`${file.name}-${file.size}-${index}`}
                          className="flex items-center justify-between gap-2 rounded-md border bg-background px-3 py-2 text-xs"
                        >
                          <div className="flex min-w-0 items-center gap-2">
                            <FileText className="size-3.5 shrink-0 text-muted-foreground" />
                            <span className="truncate font-medium text-foreground">
                              {file.name}
                            </span>
                            <span className="shrink-0 text-muted-foreground tabular-nums">
                              ({formatFileSize(file.size)})
                            </span>
                          </div>
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-xs"
                            disabled={isBusy}
                            aria-label={`Remove ${file.name}`}
                            onClick={() => removeFileAt(index)}
                          >
                            <X className="size-3.5" />
                          </Button>
                        </li>
                      ))}
                    </ul>
                  ) : null}
                </div>
              </CardContent>

              <CardFooter className="mt-5 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
                <Link
                  to="/claimant/claims"
                  className={buttonVariants({ variant: 'outline' })}
                >
                  Cancel
                </Link>
                <Button type="submit" disabled={isBusy || marketsQuery.isPending}>
                  {isBusy ? (
                    <>
                      <Loader2 className="size-4 animate-spin" />
                      {uploadingStatus ?? 'Submitting claim...'}
                    </>
                  ) : (
                    'Submit Claim'
                  )}
                </Button>
              </CardFooter>
            </form>
          </Card>

          <Card className="h-fit">
            <CardHeader>
              <CardTitle>What happens next</CardTitle>
              <CardDescription>
                How your claim moves through review.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-3 text-sm text-muted-foreground">
              <div className="space-y-1">
                <p className="font-medium text-foreground">
                  1. Reference generated
                </p>
                <p className="text-xs leading-relaxed">
                  Your claim starts in Pending Assignment with a unique tracking
                  reference. While pending, you can upload more documents or
                  withdraw it if needed.
                </p>
              </div>
              <div className="space-y-1">
                <p className="font-medium text-foreground">
                  2. Officer review
                </p>
                <p className="text-xs leading-relaxed">
                  A claims officer picks up your claim from the shared queue and
                  reviews the incident details and supporting files.
                </p>
              </div>
              <div className="space-y-1">
                <p className="font-medium text-foreground">
                  3. Follow-ups & decision
                </p>
                <p className="text-xs leading-relaxed">
                  If additional evidence is required, you will see an Action
                  Needed request directly on your claim page.
                </p>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  )
}
