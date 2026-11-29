import type { ClaimStatus } from '@/components/claimStatus'
import type { PersonSummary } from '@/lib/api'

export type { ClaimStatus }

export type ClaimType = 'MOTOR' | 'PROPERTY'

export const ALL_CLAIM_TYPES: readonly ClaimType[] = ['MOTOR', 'PROPERTY']

export function formatClaimType(claimType: ClaimType): string {
  switch (claimType) {
    case 'MOTOR':
      return 'Motor'
    case 'PROPERTY':
      return 'Property'
  }
}

export type AllowedAction =
  | 'ASSIGN'
  | 'WITHDRAW'
  | 'UPLOAD_DOCUMENT'
  | 'REQUEST_INFORMATION'
  | 'RESPOND_INFORMATION'
  | 'APPROVE'
  | 'REJECT'
  | 'RELEASE'
  | 'REASSIGN'
  | 'SETTLE'

export type DecisionType = 'APPROVED' | 'REJECTED'
export type DecisionMakerRole = 'OFFICER' | 'MANAGER'
export type InformationRequestStatus = 'OPEN' | 'RESPONDED' | 'CLOSED'

export interface MarketConfig {
  code: string
  currency: string
}

export interface ClaimDecisionSummary {
  decision: DecisionType
  reason: string | null
  settlementAmount: string | null
  decidedBy?: PersonSummary | null
  decidedByRole: DecisionMakerRole
  decidedAt: string
}

export interface OpenInformationRequestSummary {
  id: number
  requestMessage: string
  requestedBy: PersonSummary | null
  requestedAt: string
  status: InformationRequestStatus
}

export interface DocumentAttachment {
  id: number
  fileName: string
}

export interface InformationRequest {
  id: number
  requestMessage: string
  requestedBy: PersonSummary | null
  requestedAt: string
  responseMessage: string | null
  respondedAt: string | null
  status: InformationRequestStatus
  documents: DocumentAttachment[]
}

export interface TimelineActor {
  id: number | null
  name: string
  role: string
}

export interface TimelineEvent {
  id: number
  action: string
  at: string
  actor: TimelineActor
  summary: string
  details: Record<string, unknown>
}

export interface ClaimSummary {
  id: number
  claimReference: string
  claimType: ClaimType
  market: string
  currency: string
  status: ClaimStatus
  incidentDate: string
  estimatedLoss: string
  settlementAmount: string | null
  claimantName: string | null
  currentOfficerName: string | null
  createdAt: string
  updatedAt: string
}

export interface ClaimDetail {
  id: number
  claimReference: string
  claimType: ClaimType
  market: string
  currency: string
  status: ClaimStatus
  incidentDate: string
  incidentDescription: string
  estimatedLoss: string
  settlementAmount: string | null
  claimant: PersonSummary
  currentOfficer: PersonSummary | null
  withdrawalReason: string | null
  withdrawnAt: string | null
  settledAt: string | null
  openInformationRequest: OpenInformationRequestSummary | null
  decision: ClaimDecisionSummary | null
  allowedActions: AllowedAction[]
  createdAt: string
  updatedAt: string
}

export interface CreateClaimRequest {
  claimType: ClaimType
  market: string
  incidentDate: string
  incidentDescription: string
  estimatedLoss: string
}

export interface WithdrawClaimRequest {
  reason: string
}

export interface RequestInformationRequest {
  message: string
}

export interface RespondInformationRequest {
  message: string
  documentIds?: number[]
}

export interface ClaimFilters {
  page?: number
  size?: number
  sort?: string
  status?: ClaimStatus | readonly ClaimStatus[]
  type?: ClaimType
  market?: string
  q?: string
  officerId?: number
  scope?: string
}
