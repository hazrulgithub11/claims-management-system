import { api } from '@/lib/api'
import type { PageResponse } from '@/lib/api'
import type { ClaimDetail, ClaimSummary } from '@/features/claims/types'
import type {
  ClaimAssignment,
  OfficerSummary,
  QueueFilters,
  ReassignClaimRequest,
  ReleaseClaimRequest,
} from '@/features/assignments/types'

function buildQueueParams(filters: QueueFilters = {}): URLSearchParams {
  const params = new URLSearchParams()

  if (filters.page !== undefined) {
    params.set('page', String(filters.page))
  }
  if (filters.size !== undefined) {
    params.set('size', String(filters.size))
  }
  if (filters.type) {
    params.set('type', filters.type)
  }
  if (filters.market) {
    params.set('market', filters.market)
  }

  return params
}

export async function getQueue(
  filters: QueueFilters = {},
): Promise<PageResponse<ClaimSummary>> {
  const params = buildQueueParams(filters)
  const { data } = await api.get<PageResponse<ClaimSummary>>(
    '/assignments/queue',
    { params },
  )
  return data
}

export async function pickUpClaim(claimId: number): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(`/claims/${claimId}/assign`)
  return data
}

export async function releaseClaim(
  claimId: number,
  payload: ReleaseClaimRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(
    `/claims/${claimId}/release`,
    payload,
  )
  return data
}

export async function reassignClaim(
  claimId: number,
  payload: ReassignClaimRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(
    `/claims/${claimId}/reassign`,
    payload,
  )
  return data
}

export async function getClaimAssignments(
  claimId: number,
): Promise<ClaimAssignment[]> {
  const { data } = await api.get<ClaimAssignment[]>(
    `/claims/${claimId}/assignments`,
  )
  return data
}

export async function listActiveOfficers(): Promise<OfficerSummary[]> {
  const { data } = await api.get<OfficerSummary[]>('/users/officers')
  return data
}
