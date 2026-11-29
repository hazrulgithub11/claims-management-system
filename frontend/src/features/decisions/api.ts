import { api } from '@/lib/api'
import type { ClaimDetail } from '@/features/claims/types'
import type {
  ApproveClaimRequest,
  RejectClaimRequest,
  SettleClaimRequest,
} from '@/features/decisions/types'

export async function approveClaim(
  claimId: number,
  payload: ApproveClaimRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(
    `/claims/${claimId}/approve`,
    payload,
  )
  return data
}

export async function rejectClaim(
  claimId: number,
  payload: RejectClaimRequest,
): Promise<ClaimDetail> {
  const { data } = await api.post<ClaimDetail>(
    `/claims/${claimId}/reject`,
    payload,
  )
  return data
}

export async function settleClaim(
  claimId: number,
  payload?: SettleClaimRequest,
): Promise<ClaimDetail> {
  const body =
    payload && payload.note && payload.note.trim() !== ''
      ? { note: payload.note.trim() }
      : {}
  const { data } = await api.post<ClaimDetail>(
    `/claims/${claimId}/settle`,
    body,
  )
  return data
}
