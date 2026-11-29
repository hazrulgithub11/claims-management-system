import { api } from '@/lib/api'
import type { PageResponse } from '@/lib/api'
import type {
  ClaimDetail,
  ClaimFilters,
  ClaimSummary,
  CreateClaimRequest,
  InformationRequest,
  MarketConfig,
  RequestInformationRequest,
  RespondInformationRequest,
  TimelineEvent,
  WithdrawClaimRequest,
} from '@/features/claims/types'

function buildClaimFilterParams(filters: ClaimFilters = {}): URLSearchParams {
  const params = new URLSearchParams()

  if (filters.page !== undefined) {
    params.set('page', String(filters.page))
  }
  if (filters.size !== undefined) {
    params.set('size', String(filters.size))
  }
  if (filters.sort) {
    params.set('sort', filters.sort)
  }
  if (filters.status) {
    const statuses = Array.isArray(filters.status)
      ? filters.status
      : [filters.status]
    for (const status of statuses) {
      params.append('status', status)
    }
  }
  if (filters.type) {
    params.set('type', filters.type)
  }
  if (filters.market) {
    params.set('market', filters.market)
  }
  if (filters.q && filters.q.trim() !== '') {
    params.set('q', filters.q.trim())
  }
  if (filters.officerId !== undefined) {
    params.set('officerId', String(filters.officerId))
  }
  if (filters.scope) {
    params.set('scope', filters.scope)
  }

  return params
}

export async function getMarkets(): Promise<MarketConfig[]> {
  const { data } = await api.get<MarketConfig[]>('/config/markets')
  return data
}

export async function listClaims(
  filters: ClaimFilters = {},
): Promise<PageResponse<ClaimSummary>> {
  const params = buildClaimFilterParams(filters)
  const { data } = await api.get<PageResponse<ClaimSummary>>('/claims', {
    params,
  })
  return data
}

export async function getClaim(id: number): Promise<ClaimDetail> {
  const { data } = await api.get<ClaimDetail>(`/claims/${id}`)
  return data
}

export async function submitClaim(
  payload: CreateClaimRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>('/claims', payload)
  return data
}

export async function withdrawClaim(
  id: number,
  payload: WithdrawClaimRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(`/claims/${id}/withdraw`, payload)
  return data
}

export async function getClaimTimeline(id: number): Promise<TimelineEvent[]> {
  const { data } = await api.get<TimelineEvent[]>(`/claims/${id}/timeline`)
  return data
}

export async function getInformationRequests(
  id: number,
): Promise<InformationRequest[]> {
  const { data } = await api.get<InformationRequest[]>(
    `/claims/${id}/information-requests`,
  )
  return data
}

export async function requestInformation(
  id: number,
  payload: RequestInformationRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(
    `/claims/${id}/request-information`,
    payload,
  )
  return data
}

export async function respondInformation(
  id: number,
  payload: RespondInformationRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(
    `/claims/${id}/respond-information`,
    payload,
  )
  return data
}
