import type { UserRole } from '@/features/auth/types'
import type { ClaimStatus, ClaimType } from '@/features/claims/types'

export type LiabilityGroupBy = 'none' | 'market' | 'claimType'

export interface LiabilitySummaryItemResponse {
  currency: string
  outstandingExposure: string
}

export interface ManagementDashboardResponse {
  generatedAt: string
  countsByStatus: Record<ClaimStatus, number>
  openClaims: number
  oldestPendingSubmittedAt: string | null
  countsByType: Record<ClaimType, number>
  liabilitySummary: LiabilitySummaryItemResponse[]
}

export interface OfficerWorkloadResponse {
  officerId: number
  officerName: string
  underReview: number
  informationRequested: number
  approvedAwaitingSettlement: number
  totalActive: number
}

export interface TeamWorkloadResponse {
  generatedAt: string
  pendingAssignment: number
  officers: OfficerWorkloadResponse[]
}

export interface PersonPerformanceResponse {
  userId: number
  name: string
  role: UserRole
  processed: number
  approvals: number
  rejections: number
  settled: number
  releases: number
  avgHandlingHours: number | string | null
  avgTimeToDecisionHours: number | string | null
}

export interface TeamPerformanceSummaryResponse {
  processed: number
  approvals: number
  rejections: number
  settled: number
  avgHandlingHours: number | string | null
  avgTimeToDecisionHours: number | string | null
}

export interface TeamPerformanceResponse {
  generatedAt: string
  from: string | null
  to: string | null
  people: PersonPerformanceResponse[]
  team: TeamPerformanceSummaryResponse
}

export interface LiabilityCurrencyTotalResponse {
  currency: string
  openEstimatedExposure: string
  approvedNotSettled: string
  outstandingExposure: string
  totalApprovedSettlement: string
  totalSettled: string
  openClaimCount: number
  approvedNotSettledCount: number
}

export interface LiabilityBreakdownRowResponse {
  group: string
  currency: string
  openEstimatedExposure: string
  approvedNotSettled: string
  outstandingExposure: string
  totalApprovedSettlement: string
  totalSettled: string
}

export interface LiabilityExposureResponse {
  generatedAt: string
  totals: LiabilityCurrencyTotalResponse[]
  breakdown: LiabilityBreakdownRowResponse[]
}

export interface PerformanceQueryParams {
  from?: string
  to?: string
}

export interface LiabilityQueryParams {
  groupBy?: LiabilityGroupBy
  market?: string
  claimType?: ClaimType
}
