export interface ApproveClaimRequest {
  settlementAmount: string
  note?: string
}

export interface RejectClaimRequest {
  reason: string
}

export interface SettleClaimRequest {
  note?: string
}
