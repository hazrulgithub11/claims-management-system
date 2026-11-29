import type { ClaimType } from '@/features/claims/types'
import type { PersonSummary } from '@/lib/api'

export type AssignmentStatus = 'ACTIVE' | 'RELEASED' | 'REASSIGNED' | 'COMPLETED'

export interface ClaimAssignment {
  id: number
  officer: PersonSummary
  assignedBy: PersonSummary
  assignedAt: string
  releasedAt: string | null
  releaseReason: string | null
  assignmentStatus: AssignmentStatus
}

export interface OfficerSummary {
  id: number
  name: string
  email: string
  activeClaims: number
}

export interface ReleaseClaimRequest {
  reason: string
}

export interface ReassignClaimRequest {
  officerId: number
  reason: string
}

export interface QueueFilters {
  page?: number
  size?: number
  type?: ClaimType
  market?: string
}
