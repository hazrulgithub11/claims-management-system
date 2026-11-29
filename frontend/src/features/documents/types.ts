import type { PersonSummary } from '@/lib/api'

export interface ClaimDocument {
  id: number
  fileName: string
  fileType: string
  sizeBytes: number
  uploadedBy: PersonSummary
  uploadedAt: string
  informationRequestId: number | null
}
